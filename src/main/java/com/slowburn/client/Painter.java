package com.slowburn.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.slowburn.SlowBurn;
import com.slowburn.person.Wear;
import com.slowburn.person.Who;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/** Draws somebody: their skin, their face as it is this moment, what they're wearing, their hair. */
public final class Painter {
    private static final Map<String, ResourceLocation> PLACES = new HashMap<>();
    private static final Map<Wear, Skirt.Cut> SKIRTS = new EnumMap<>(Wear.class);
    private static final Map<Wear, String[]> JEWELS = new EnumMap<>(Wear.class);
    private static final ResourceLocation WHITE = folk("white");

    static {
        SKIRTS.put(Wear.RED, new Skirt.Cut(11.6f, 2.6f, 0xB3122A, Skirt.Stuff.SATIN, 0));
        SKIRTS.put(Wear.VELVET, new Skirt.Cut(11.6f, 1.9f, 0x211C28, Skirt.Stuff.VELVET, 0));
        SKIRTS.put(Wear.GOLD, new Skirt.Cut(11.6f, 1.7f, 0xC9962E, Skirt.Stuff.SEQUINS, 0));
        SKIRTS.put(Wear.SILVER, new Skirt.Cut(11.7f, 3.3f, 0xB9C2DA, Skirt.Stuff.SATIN, 0xEEF2FF));
        SKIRTS.put(Wear.EMERALD, new Skirt.Cut(11.6f, 2.4f, 0x0E6B4C, Skirt.Stuff.SATIN, 0));
        SKIRTS.put(Wear.BRIDE, new Skirt.Cut(11.8f, 5.2f, 0xF6F1EA, Skirt.Stuff.LACE, 0xFFFFFF));
        SKIRTS.put(Wear.BAKER, new Skirt.Cut(7.2f, 2.0f, 0x7A5238, Skirt.Stuff.COTTON, 0));
        SKIRTS.put(Wear.DOCTOR, new Skirt.Cut(6.8f, 0.7f, 0x33425A, Skirt.Stuff.COTTON, 0));
        SKIRTS.put(Wear.ODD, new Skirt.Cut(10.6f, 2.9f, 0x7C6AA8, Skirt.Stuff.COTTON, 0xCFC4EA));
        JEWELS.put(Wear.RED, new String[] { "ear.ruby", "neck.ruby" });
        JEWELS.put(Wear.VELVET, new String[] { "ear.pearl", "neck.pearl" });
        JEWELS.put(Wear.GOLD, new String[] { "ear.gold" });
        JEWELS.put(Wear.SILVER, new String[] { "ear.moon", "neck.moon" });
        JEWELS.put(Wear.EMERALD, new String[] { "ear.green", "neck.gold" });
        JEWELS.put(Wear.BRIDE, new String[] { "ear.pearl", "flower" });
    }

    static ResourceLocation folk(String n) {
        return PLACES.computeIfAbsent(n, k -> new ResourceLocation(SlowBurn.ID, "textures/folk/" + k + ".png"));
    }

    public static boolean skirt(Wear w) {
        return SKIRTS.containsKey(w);
    }

    /** Whether they're near enough for a face with a shape. */
    static boolean fine = true;

    /** One of the people of the town. */
    public static void folk(Who who, Wear wear, Doll d, Pose q, PoseStack p, MultiBufferSource to, int light, int overlay, float swayX, float swayZ, float spin) {
        d.slim = who.her;
        d.colour(1, 1, 1, 1).draw(p, to.getBuffer(RenderType.entityCutoutNoCull(folk("skin_" + who.id()))), light, overlay, Doll.HEAD | Doll.BODY, 0);
        if (fine) {
            Doll.at(p, d.head);
            Visage.draw(who, q, p, to, light);
            p.popPose();
        } else {
            face(who.id(), d, q, p, to, light);
        }
        dress(wear, d, p, to, light, overlay, swayX, swayZ, spin, true);
        VertexConsumer v = to.getBuffer(RenderType.entityCutoutNoCull(WHITE));
        Doll.at(p, d.head);
        part(who.id(), p, v, light);
        if (who == Who.OREN) {
            part("glasses", p, v, light);
        } else if (who == Who.RAF) {
            part("ear.one", p, v, light);
        }
        p.popPose();
        // long hair hangs: it doesn't lean as far as the head does, and it lags behind
        Vox fall = Vox.get(who.id() + ".fall");
        if (fall != null) {
            // it hangs from where it begins, which for a tail is high up behind
            float jy = who == Who.NADIA ? 1 : -2, jz = who == Who.NADIA ? -7.6f : -4;
            Matrix4f m = new Matrix4f(d.head).translate(0, jy, jz);
            Doll.at(p, mix(m, new Matrix4f(d.chest), 0.62f));
            p.mulPose(com.mojang.math.Axis.XP.rotationDegrees(Mth.clamp(-swayZ * 5, -14, 10)));
            p.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(Mth.clamp(-swayX * 5, -12, 12)));
            p.translate(0, -jy, -jz);
            fall.draw(p, v, light, 0xFFFFFF);
            p.popPose();
        }
    }

    private static final int[] HAIR = { 0x1C1518, 0x2E211C, 0x4A3222, 0x6E4A2C, 0x9A6A38, 0xD8B878, 0xA8462A, 0xB8B4B8, 0x3A2A48, 0x24303E }, CLOTH = { 0x8E3A4A, 0x3A5A7A, 0xD8A03A, 0x4A7A5A, 0xE8DCD0, 0x2E2E3A, 0xB86A8A, 0x6A5A8A };

    /** One of the crowd: who they are goes by a number. */
    static void stranger(int seed, Doll d, Pose q, PoseStack p, MultiBufferSource to, int light, int overlay, float swayX, float swayZ, boolean near) {
        boolean her = (seed & 1) == 0;
        int tone = (seed >> 1 & 63) % 6, style = her ? new int[] { 3, 4, 5, 6, 7, 2, 4, 3 }[seed >> 7 & 7] : new int[] { 0, 1, 2, 0, 1, 8, 0, 1 }[seed >> 7 & 7];
        int hair = HAIR[(seed >> 10 & 63) % (tone > 2 ? 4 : HAIR.length)], wear = her ? new int[] { 0, 2, 5, 6, 8, 9, 10, 12, 13, 14, 15, 13, 9, 4, 1, 15 }[seed >> 16 & 15] : new int[] { 0, 1, 2, 3, 4, 5, 6, 7, 8, 10, 11, 1, 3, 4, 11, 7 }[seed >> 16 & 15];
        int skin = Visage.TONES[tone];
        float r = (skin >> 16 & 255) / 255f, g = (skin >> 8 & 255) / 255f, b = (skin & 255) / 255f;
        d.slim = her;
        d.colour(r, g, b, 1).draw(p, to.getBuffer(RenderType.entityCutoutNoCull(folk("bare"))), light, overlay, Doll.HEAD | Doll.BODY, 0);
        d.colour(1, 1, 1, 1).draw(p, to.getBuffer(RenderType.entityCutoutNoCull(folk("wear_s" + wear + (her ? "_slim" : "")))), light, overlay, Doll.BODY | Doll.JACKET, 0.16f);
        if (near) {
            Doll.at(p, d.head);
            Visage.stranger(seed, her, tone, hair, q, p, to, light);
            p.popPose();
        } else {
            face(her ? tone < 2 ? "isla" : tone < 4 ? "nadia" : "juno" : tone < 2 ? "cass" : tone < 4 ? "theo" : "dev", d, q, p, to, light);
        }
        VertexConsumer v = to.getBuffer(RenderType.entityCutoutNoCull(WHITE));
        int over = style == 7 || style == 8 ? CLOTH[seed >> 20 & 7] : hair;
        // the greys that it's made of are darker than white
        over = lift(over);
        Vox x = Vox.get("h" + style), fall = Vox.get("h" + style + ".fall");
        if (x != null) {
            Doll.at(p, d.head);
            x.draw(p, v, light, over);
            p.popPose();
        }
        if (fall != null) {
            Doll.at(p, mix(new Matrix4f(d.head).translate(0, -2, -4), new Matrix4f(d.chest), 0.6f));
            p.mulPose(com.mojang.math.Axis.XP.rotationDegrees(Mth.clamp(-swayZ * 5, -14, 10)));
            p.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(Mth.clamp(-swayX * 5, -12, 12)));
            p.translate(0, 2, 4);
            fall.draw(p, v, light, over);
            p.popPose();
        }
    }

    private static int lift(int c) {
        int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
        float k = Math.min(1.5f, 255f / Math.max(1, Math.max(r, Math.max(g, b))));
        return (int) (r * k) << 16 | (int) (g * k) << 8 | (int) (b * k);
    }

    private static Matrix4f mix(Matrix4f a, Matrix4f b, float t) {
        org.joml.Quaternionf q = new org.joml.Quaternionf().setFromNormalized(a).slerp(new org.joml.Quaternionf().setFromNormalized(b), t);
        org.joml.Vector3f v = a.getTranslation(new org.joml.Vector3f());
        return new Matrix4f().translate(v).rotate(q);
    }

    private static void part(String n, PoseStack p, VertexConsumer v, int light) {
        Vox x = Vox.get(n);
        if (x != null) {
            x.draw(p, v, light, 0xFFFFFF);
        }
    }

    /** What somebody has on, over their skin. */
    public static void dress(Wear wear, Doll d, PoseStack p, MultiBufferSource to, int light, int overlay, float swayX, float swayZ, float spin, boolean head) {
        if (wear == null) {
            return;
        }
        d.colour(1, 1, 1, 1).draw(p, to.getBuffer(RenderType.entityCutoutNoCull(folk("wear_" + wear.id() + (d.slim ? "_slim" : "")))), light, overlay, Doll.BODY | Doll.JACKET, 0.16f);
        VertexConsumer v = to.getBuffer(RenderType.entityCutoutNoCull(WHITE));
        Skirt.Cut c = SKIRTS.get(wear);
        if (c != null) {
            Skirt.draw(d, c, p, v, light, swayX, swayZ, spin);
        }
        String[] jewels = JEWELS.get(wear);
        if (jewels != null) {
            for (String j : jewels) {
                if (!head && !j.startsWith("neck")) {
                    continue;
                }
                Doll.at(p, j.startsWith("neck") ? d.chest : d.head);
                part(j, p, v, light);
                p.popPose();
            }
        }
    }

    // ------------------------------------------------------------------ faces

    static void face(String id, Doll d, Pose q, PoseStack p, MultiBufferSource to, int light) {
        float[] v = q.v;
        VertexConsumer f = to.getBuffer(RenderType.entityTranslucent(folk("face_" + id)));
        Doll.at(p, d.head);
        float lid = v[Pose.LID], smile = v[Pose.SMILE];
        int gx = v[Pose.GX] < -0.34f ? 0 : v[Pose.GX] > 0.34f ? 2 : 1, gy = v[Pose.GY] > 0.5f ? 0 : v[Pose.GY] < -0.5f ? 2 : 1;
        int eyes = lid > 0.72f ? smile > 0.75f ? 16 : 15 : lid > 0.28f ? 9 + (gy == 2 ? 3 : 0) + gx : lid < -0.3f ? 17 : gy * 3 + gx;
        cell(p, f, eyes, 4.012f, light, 1);
        float up = v[Pose.BROW], fr = v[Pose.FROWN];
        cell(p, f, fr > 0.5f ? 22 : fr < -0.5f ? 23 : up > 1.2f ? 24 : up > 0.5f ? 21 : 20, 4.02f, light, 1);
        float pout = v[Pose.PUCKER], open = v[Pose.OPEN];
        cell(p, f, pout > 0.4f ? 34 : open > 0.8f ? 33 : open > 0.3f ? smile > 0.6f ? 30 : 31 : smile > 0.9f ? 30 : smile > 0.4f ? 29 : smile < -0.4f ? 32 : v[Pose.TT] == -99 ? 35 : 28, 4.016f, light, 1);
        if (v[Pose.BLUSH] > 0.02f) {
            cell(p, f, 40, 4.024f, light, Math.min(1, v[Pose.BLUSH]));
        }
        if (pout > 0.05f) {
            lips(id, p, to.getBuffer(RenderType.entityCutoutNoCull(WHITE)), Math.min(1, pout), open, light);
        }
        p.popPose();
    }

    static final float LIP = 0.85f;

    /** A player's own face can't change, except that eyes can close over it, cheeks can go red and lips can be put forward. */
    static void yours(You.Look l, Doll d, Pose q, PoseStack p, MultiBufferSource to, int light) {
        float[] v = q.v;
        int tone = l.tone();
        float r = (tone >> 16 & 255) / 255f, g = (tone >> 8 & 255) / 255f, b = (tone & 255) / 255f, z = l.mask() ? 4.54f : 4.02f;
        Doll.at(p, d.head);
        if (v[Pose.LID] > 0.72f) {
            VertexConsumer w = to.getBuffer(RenderType.entityCutoutNoCull(WHITE));
            Matrix4f m = p.last().pose();
            Matrix3f n = p.last().normal();
            float[] out = { 0, 0, 1 };
            float hi = 8 - l.top(), lo = 7 - l.bottom();
            for (int side = 0; side < 2; side++) {
                float x0 = side == 0 ? -3 : 1, x1 = x0 + 2;
                Vox.quad(m, n, w, light, r * 0.93f, g * 0.86f, b * 0.84f, out, x0, hi, z, x0, lo, z, x1, lo, z, x1, hi, z);
                Vox.quad(m, n, w, light, 0.13f, 0.09f, 0.10f, out, x0, lo + 0.5f, z + 0.01f, x0, lo, z + 0.01f, x1, lo, z + 0.01f, x1, lo + 0.5f, z + 0.01f);
            }
        }
        if (v[Pose.BLUSH] > 0.02f) {
            cell(p, to.getBuffer(RenderType.entityTranslucent(folk("face_you"))), 2, z - 0.006f, light, 1, 1, 1, Math.min(0.75f, v[Pose.BLUSH] * 0.7f));
        }
        if (v[Pose.PUCKER] > 0.05f) {
p.pushPose();
            p.translate(0, 0, l.mask() ? 0.52f : 0);
            Visage.lips(tone, q, p, to, light);
            p.popPose();
        }
        p.popPose();
    }

    /** Lips that are put forward for a kiss stand out from the face a little. */
    private static void lips(String id, PoseStack p, VertexConsumer v, float out, float open, int light) {
        Who w = Who.named(id);
        int c = w == null ? 0xC0685E : LIPS[w.ordinal()];
        slabs(p, v, (c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, out, open, light);
    }

    private static void slabs(PoseStack p, VertexConsumer v, float r, float g, float b, float out, float open, int light) {
        float z = 4.0f + LIP * out, o = Math.min(0.12f, open * 0.12f);
        slab(p, v, light, r * 0.92f, g * 0.88f, b * 0.88f, -0.95f, 1.5f + o, 0.95f, 1.92f, z);
        slab(p, v, light, Math.min(1, r * 1.08f), Math.min(1, g * 1.06f), Math.min(1, b * 1.06f), -0.8f, 1.04f, 0.8f, 1.5f - o, z);
    }

    private static final int[] LIPS = { 0xC25A54, 0xB0705E, 0x8E2F3A, 0xA05A46, 0xCE6E70, 0x96503E, 0xB4687A, 0x8A4838, 0xA2363E, 0xBC6E5E };

    private static void slab(PoseStack p, VertexConsumer v, int light, float r, float g, float b, float x0, float y0, float x1, float y1, float z) {
        Matrix4f m = p.last().pose();
        Matrix3f n = p.last().normal();
        float w = 3.98f;
        Vox.quad(m, n, v, light, r, g, b, new float[] { 0, 0, 1 }, x0, y1, z, x0, y0, z, x1, y0, z, x1, y1, z);
        Vox.quad(m, n, v, light, r * 0.9f, g * 0.9f, b * 0.9f, new float[] { 0, 1, 0 }, x0, y1, w, x0, y1, z, x1, y1, z, x1, y1, w);
        Vox.quad(m, n, v, light, r * 0.8f, g * 0.8f, b * 0.8f, new float[] { 0, -1, 0 }, x0, y0, z, x0, y0, w, x1, y0, w, x1, y0, z);
        Vox.quad(m, n, v, light, r * 0.9f, g * 0.9f, b * 0.9f, new float[] { -1, 0, 0 }, x0, y1, w, x0, y0, w, x0, y0, z, x0, y1, z);
        Vox.quad(m, n, v, light, r * 0.9f, g * 0.9f, b * 0.9f, new float[] { 1, 0, 0 }, x1, y1, z, x1, y0, z, x1, y0, w, x1, y1, w);
    }

    private static void cell(PoseStack p, VertexConsumer to, int n, float z, int light, float a) {
        cell(p, to, n, z, light, 1, 1, 1, a);
    }

    private static void cell(PoseStack p, VertexConsumer to, int n, float z, int light, float r, float g, float b, float a) {
        Matrix4f m = p.last().pose();
        Matrix3f k = p.last().normal();
        float u = (n % 8) / 8f, v = (n / 8) / 8f, s = 1 / 8f;
        to.vertex(m, -4, 8, z).color(r, g, b, a).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(k, 0, 0, 1).endVertex();
        to.vertex(m, -4, 0, z).color(r, g, b, a).uv(u, v + s).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(k, 0, 0, 1).endVertex();
        to.vertex(m, 4, 0, z).color(r, g, b, a).uv(u + s, v + s).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(k, 0, 0, 1).endVertex();
        to.vertex(m, 4, 8, z).color(r, g, b, a).uv(u + s, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(k, 0, 0, 1).endVertex();
    }

    private Painter() {
    }
}
