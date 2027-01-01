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
        JEWELS.put(Wear.DOCTOR, new String[] { "neck.doctor" });
        JEWELS.put(Wear.EMERALD, new String[] { "ear.green", "neck.gold" });
        JEWELS.put(Wear.BRIDE, new String[] { "ear.pearl", "flower" });
    }

    static ResourceLocation folk(String n) {
        return PLACES.computeIfAbsent(n, k -> new ResourceLocation(SlowBurn.ID, "textures/folk/" + k + ".png"));
    }

    public static boolean skirt(Wear w) {
        return SKIRTS.containsKey(w);
    }

    /** How much there is to see of them from here: everything, most of it, or only what can be seen from across a square. */
    static int lod;

    private static long last;
    private static float took = 0.012f;
    private static int slow, held;

    /** Another picture has been drawn. If they come slowly, people further away are drawn with less detail, and nobody has to be left out. */
    static void frame() {
        long now = System.nanoTime();
        float d = (now - last) / 1.0E9f;
        last = now;
        if (d <= 0 || d > 0.5f || net.minecraft.client.Minecraft.getInstance().options.framerateLimit().get() < 45) {
            return;
        }
        took += (d - took) * 0.04f;
        if (++held > 90 && took > 1 / 34f && slow < 2) {
            slow++;
            held = 0;
        } else if (held > 400 && took < 1 / 75f && slow > 0) {
            slow--;
            held = 0;
        }
    }

    /** How much of somebody has to be drawn at this distance, which is squared. */
    static int lod(double far, boolean crowd) {
        double k = slow == 0 ? 1 : slow == 1 ? 0.45 : 0.2, near = crowd ? 2.8 * 2.8 : 5.5 * 5.5, mid = crowd ? 8.5 * 8.5 : 14 * 14;
        return far < near * k ? 0 : far < mid * k ? 1 : 2;
    }

    static final int[] TONES = { 0xF4D6BE, 0xE6BC96, 0xCF9A6E, 0xAE7448, 0x85543A, 0x5E3A28 };
    private static final int[] LASHES = { 0x2A1610, 0x0E0E12, 0x0C070A, 0x1A100A, 0x241A12, 0x0C0A0A, 0x2A2634, 0x0E0A08, 0x0C090B, 0x3A1C0E };

    /** One of the people of the town. */
    public static void folk(Who who, Wear wear, Doll d, Pose q, PoseStack p, MultiBufferSource to, int light, int overlay, float swayX, float swayZ, float spin) {
        Flesh f = Flesh.of(who.id(), d, q, p, light, overlay, lod);
        if (f == null) {
            return;
        }
        Skirt.Cut c = SKIRTS.get(wear);
        f.skin(to, who.id(), Flesh.tone(who.id()), Flesh.cloth(wear.id() + (d.slim ? "_slim" : "")), c == null ? 0 : c.length());
        f.face(to, who.id(), LASHES[who.ordinal()]);
        clothes(f, wear, d, p, to, light, swayX, swayZ, spin, true);
        VertexConsumer v = to.getBuffer(RenderType.entityCutoutNoCull(WHITE));
        Doll.at(p, d.head);
        if (lod < 2) {
            if (who == Who.OREN) {
                Wares.glasses(who.id(), p, v, light, 0x4A2E1A);
            } else if (who == Who.RAF) {
                Wares.ears("ear.one", who.id(), p, v, light);
            }
        }
        p.popPose();
        boolean curls = who == Who.JUNO || who == Who.OREN;
        hair(who.id(), d, p, to.getBuffer(RenderType.entityCutoutNoCull(folk(curls ? "curls" : "hair"))), light, 0xFFFFFF, swayX, swayZ, who == Who.NADIA);
    }

    /** Somebody you haven't met: only what they'd look like in the dark. */
    static void shadow(Who who, Doll d, Pose q, PoseStack p, MultiBufferSource to, int light) {
        Flesh f = Flesh.of(who.id(), d, q, p, light, OverlayTexture.NO_OVERLAY, 1);
        if (f != null) {
            f.shadow(to.getBuffer(RenderType.entityCutoutNoCull(WHITE)), 0.40f, 0.31f, 0.34f);
            hair(who.id(), d, p, to.getBuffer(RenderType.entityCutoutNoCull(WHITE)), light, 0x5C484E, 0, 0, who == Who.NADIA);
        }
    }

    /** It sits on the head; and what's long hangs, and doesn't lean as far as the head does, and lags behind. */
    private static void hair(String name, Doll d, PoseStack p, VertexConsumer v, int light, int over, float swayX, float swayZ, boolean tail) {
        String size = lod == 0 ? "" : "." + lod;
        Locks near = Locks.get(name + size), fall = Locks.get(name + ".fall" + size);
        if (near != null) {
            Doll.at(p, d.head);
            near.draw(p, v, light, over, Locks.combs);
            p.popPose();
        }
        if (fall != null) {
            // it hangs from where it begins, which for a tail is high up behind
            float jy = tail ? 1 : -2, jz = tail ? -7.6f : -4;
            Matrix4f m = new Matrix4f(d.head).translate(0, jy, jz);
            Matrix4f hung = mix(m, new Matrix4f(d.chest), 0.62f);
            float[][] by = null;
            if (Locks.combs != null) {
                // the same hands, as they are for what hangs
                Matrix4f to = new Matrix4f(hung).translate(0, -jy, -jz).invertAffine().mul(d.head);
                by = new float[Locks.combs.length][];
                for (int i = 0; i < by.length; i++) {
                    float[] c = Locks.combs[i].clone();
                    org.joml.Vector3f at = to.transformPosition(new org.joml.Vector3f(c[0], c[1], c[2])), go = to.transformDirection(new org.joml.Vector3f(c[3], c[4], c[5]));
                    by[i] = new float[] { at.x, at.y, at.z, go.x, go.y, go.z, c[6], c[7] };
                }
            }
            Doll.at(p, hung);
            p.mulPose(com.mojang.math.Axis.XP.rotationDegrees(Mth.clamp(-swayZ * 5, -14, 10)));
            p.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(Mth.clamp(-swayX * 5, -12, 12)));
            p.translate(0, -jy, -jz);
            fall.draw(p, v, light, over, by);
            p.popPose();
        }
    }

    private static final int[] HAIR = { 0x1C1518, 0x2E211C, 0x4A3222, 0x6E4A2C, 0x9A6A38, 0xD8B878, 0xA8462A, 0xB8B4B8, 0x3A2A48, 0x24303E }, CLOTH = { 0x8E3A4A, 0x3A5A7A, 0xD8A03A, 0x4A7A5A, 0xE8DCD0, 0x2E2E3A, 0xB86A8A, 0x6A5A8A };

    /** The face that one of the crowd has. */
    static String face(int seed) {
        return ((seed & 1) == 0 ? "her" : "his") + (seed >> 1 & 63) % 6 / 2;
    }

    /** One of the crowd: who they are goes by a number. */
    static void stranger(int seed, Doll d, Pose q, PoseStack p, MultiBufferSource to, int light, int overlay, float swayX, float swayZ) {
        boolean her = (seed & 1) == 0;
        int tone = (seed >> 1 & 63) % 6, style = her ? new int[] { 3, 4, 5, 6, 7, 2, 4, 3 }[seed >> 7 & 7] : new int[] { 0, 1, 2, 0, 1, 8, 0, 1 }[seed >> 7 & 7];
        int hair = HAIR[(seed >> 10 & 63) % (tone > 2 ? 4 : HAIR.length)], wear = her ? new int[] { 0, 2, 5, 6, 8, 9, 10, 12, 13, 14, 15, 13, 9, 4, 1, 15 }[seed >> 16 & 15] : new int[] { 0, 1, 2, 3, 4, 5, 6, 7, 8, 10, 11, 1, 3, 4, 11, 7 }[seed >> 16 & 15];
        Flesh f = Flesh.of(face(seed), d, q, p, light, overlay, lod);
        if (f == null) {
            return;
        }
        String on = "s" + wear + (her ? "_slim" : "");
        int[] rows = Flesh.cloth(on);
        f.skin(to, "x" + (her ? 1 : 0) + tone, TONES[tone], rows, 0);
        f.face(to, "x" + (tone > 2 ? 2 + (seed >> 13 & 7) % 3 : (seed >> 13 & 7) % 6), 0x140C0E);
        VertexConsumer w = to.getBuffer(RenderType.entityCutoutNoCull(folk("cloth_" + on)));
        f.cloth(w, FAT, false, null, 0, false, 1, 1, 1, 1);
        f.cloth(w, FAT + 0.14f, true, rows, 0, false, 1, 1, 1, 1);
        // the greys that it's made of are darker than white, and wool doesn't have strands
        int over = lift(style == 7 || style == 8 ? CLOTH[seed >> 20 & 7] : hair);
        VertexConsumer v = to.getBuffer(RenderType.entityCutoutNoCull(style > 6 ? WHITE : folk(style == 2 ? "curls" : "hair")));
        hair(style == 2 && !her ? "h2b" : "h" + style, d, p, v, light, over, swayX, swayZ, false);
    }

    /** How far clothes stand off from whoever is in them. */
    static final float FAT = 0.10f;

    private static void clothes(Flesh f, Wear wear, Doll d, PoseStack p, MultiBufferSource to, int light, float swayX, float swayZ, float spin, boolean head) {
        String on = wear.id() + (d.slim ? "_slim" : "");
        Skirt.Cut c = SKIRTS.get(wear);
        float skirt = c == null ? 0 : c.length();
        VertexConsumer w = to.getBuffer(RenderType.entityCutoutNoCull(folk("cloth_" + on)));
        f.cloth(w, FAT, false, null, skirt, false, 1, 1, 1, 1);
        f.cloth(w, FAT + 0.16f, true, Flesh.cloth(on), skirt, c != null && c.stuff() != Skirt.Stuff.COTTON, 1, 1, 1, 1);
        if (c != null) {
            Gown.draw(d, c, p, to, light, swayX, swayZ, spin);
        }
        String[] jewels = JEWELS.get(wear);
        if (jewels != null && lod < 2) {
            VertexConsumer v = to.getBuffer(RenderType.entityCutoutNoCull(WHITE));
            for (String j : jewels) {
                if (j.startsWith("neck")) {
                    Wares.neck(j, d, p, v, light);
                    continue;
                }
                if (!head) {
                    continue;
                }
                Doll.at(p, d.head);
                if (j.startsWith("ear")) {
                    Wares.ears(j, d.who, p, v, light);
                } else {
                    Wares.flower(p, v, light);
                }
                p.popPose();
            }
        }
    }

    /** You: the shape of a person, with the colours of your own skin, in what it wears or in what you've put on. */
    static void self(You.Look look, ResourceLocation skin, Wear wear, Doll d, Pose q, PoseStack p, MultiBufferSource to, int light, int overlay, float swayX, float swayZ, float spin, boolean head) {
        Flesh f = Flesh.of(d.who, d, q, p, light, overlay, lod);
        if (f == null) {
            return;
        }
        boolean face = head && look.kind() >= 0;
        if (face) {
            f.face(to, "x" + (d.slim ? 1 : 0) + look.kind(), look.tone(), TONES[look.kind()]);
            f.face(to, "x" + look.iris(), 0x140C0E);
        }
        Skirt.Cut c = wear == null ? null : SKIRTS.get(wear);
        if (wear == null && !look.dressed()) {
            // a shirt and trousers, for somebody whose skin hasn't got any
            String on = "s0" + (d.slim ? "_slim" : "");
            int[] rows = Flesh.cloth(on);
            f.arms(to, look.tone(), rows, 0);
            VertexConsumer v = to.getBuffer(RenderType.entityCutoutNoCull(folk("cloth_" + on)));
            f.cloth(v, FAT, false, null, 0, false, 1, 1, 1, 1);
            f.cloth(v, FAT + 0.14f, true, rows, 0, false, 1, 1, 1, 1);
        } else if (wear == null) {
            f.hands(to, look.tone());
            f.cloth(to.getBuffer(RenderType.entityCutoutNoCull(skin)), 0.06f, false, null, 0, false, 1, 1, 1, 1);
            f.cloth(to.getBuffer(RenderType.entityTranslucent(skin)), 0.22f, true, null, 0, false, 1, 1, 1, 1);
        } else {
            f.arms(to, look.tone(), Flesh.cloth(wear.id() + (d.slim ? "_slim" : "")), c == null ? 0 : c.length());
            clothes(f, wear, d, p, to, light, swayX, swayZ, spin, head);
        }
        if (face && look.hair() >= 0) {
            hair(d.slim ? "h3" : "h0", d, p, to.getBuffer(RenderType.entityCutoutNoCull(folk("hair"))), light, lift(look.hair()), swayX, swayZ, false);
        }
    }

    private static int lift(int c) {
        int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
        float k = Math.min(1.5f, 255f / Math.max(1, Math.max(r, Math.max(g, b))));
        return (int) (r * k) << 16 | (int) (g * k) << 8 | (int) (b * k);
    }

    private static Matrix4f mix(Matrix4f a, Matrix4f b, float t) {
        org.joml.Quaternionf q = a.getNormalizedRotation(new org.joml.Quaternionf()).slerp(b.getNormalizedRotation(new org.joml.Quaternionf()), t);
        org.joml.Vector3f v = a.getTranslation(new org.joml.Vector3f());
        return new Matrix4f().translate(v).rotate(q).scale(a.getScale(new org.joml.Vector3f()).x);
    }

    private static void part(String n, PoseStack p, VertexConsumer v, int light) {
        Vox x = Vox.get(n);
        if (x != null) {
            x.draw(p, v, light, 0xFFFFFF);
        }
    }

    /** What a player has on, over their skin, while they're made of blocks. */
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
                boolean neck = j.startsWith("neck");
                if (!head && !neck || Vox.get(j) == null) {
                    continue;
                }
                Doll.at(p, neck ? d.chest : d.head);
                part(j, p, v, light);
                p.popPose();
            }
        }
    }

    // ------------------------------------------------------------------ faces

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
            slabs(p, to.getBuffer(RenderType.entityCutoutNoCull(WHITE)), Math.min(1, r * 0.84f + 0.10f), g * 0.52f, b * 0.52f, Math.min(1, v[Pose.PUCKER]), v[Pose.OPEN], light);
            p.popPose();
        }
        p.popPose();
    }

    private static void slabs(PoseStack p, VertexConsumer v, float r, float g, float b, float out, float open, int light) {
        float z = 4.0f + LIP * out, o = Math.min(0.12f, open * 0.12f);
        slab(p, v, light, r * 0.92f, g * 0.88f, b * 0.88f, -0.95f, 1.5f + o, 0.95f, 1.92f, z);
        slab(p, v, light, Math.min(1, r * 1.08f), Math.min(1, g * 1.06f), Math.min(1, b * 1.06f), -0.8f, 1.04f, 0.8f, 1.5f - o, z);
    }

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
