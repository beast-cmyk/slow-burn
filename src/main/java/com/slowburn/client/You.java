package com.slowburn.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.slowburn.SlowBurn;
import com.slowburn.person.Mood;
import com.slowburn.person.Wear;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;

/** Players: in their own skins, with something else on over them when they've dressed up. */
@Mod.EventBusSubscriber(modid = SlowBurn.ID, value = Dist.CLIENT)
public final class You {
    private static final Map<Integer, Wear> WEARS = new HashMap<>();
    /**
     * What a skin looks like: its colour, which rows of the face the eyes are in, and whether there's something over the face; and which of
     * the tones that people have is nearest to it (or -1, for robots and frogs), what colour the hair is (or -1), and the eyes. And whether
     * it has clothes on: a picture of bare skin is fine on blocks, but not on somebody with the shape of a person.
     */
    record Look(int tone, int top, int bottom, boolean mask, int kind, int hair, int iris, boolean dressed) {
    }

    private static final Map<ResourceLocation, Look> LOOKS = new HashMap<>();
    private static final Doll DOLL = new Doll();
    private static final Pose POSE = new Pose();

    static void wears(int id, Wear w) {
        if (w == null) {
            WEARS.remove(id);
        } else {
            WEARS.put(id, w);
        }
    }

    static Wear of(int id) {
        return WEARS.get(id);
    }

    static void forget() {
        WEARS.clear();
        LOOKS.clear();
    }

    /** Somebody in this body, wherever it's been put. */
    static void draw(AbstractClientPlayer p, Doll d, Pose q, PoseStack s, MultiBufferSource to, int light, int overlay, float swayX, float swayZ, float spin, boolean faces, boolean head) {
        ResourceLocation skin = p.getSkinTextureLocation();
        d.slim = "slim".equals(p.getModelName());
        Wear w = of(p.getId());
        VertexConsumer v = to.getBuffer(RenderType.entityCutoutNoCull(skin));
        Look look = look(skin);
        int tone = look.tone;
        if (d.real) {
            Painter.self(look, skin, w, d, q, s, to, light, overlay, swayX, swayZ, spin, head);
            if (head && look.kind < 0) {
                d.colour(1, 1, 1, 1).draw(s, to.getBuffer(RenderType.entityCutoutNoCull(skin)), light, overlay, Doll.HEAD, 0);
                d.draw(s, to.getBuffer(RenderType.entityTranslucent(skin)), light, overlay, Doll.HAT, 0);
                Painter.yours(look, d, q, s, to, light);
            }
            return;
        }
        if (w == null) {
            d.colour(1, 1, 1, 1).draw(s, v, light, overlay, head ? Doll.HEAD | Doll.BODY : Doll.BODY, 0);
            d.draw(s, to.getBuffer(RenderType.entityTranslucent(skin)), light, overlay, head ? Doll.HAT | Doll.JACKET : Doll.JACKET, 0);
        } else {
            if (head) {
                d.colour(1, 1, 1, 1).draw(s, v, light, overlay, Doll.HEAD, 0);
                d.draw(s, to.getBuffer(RenderType.entityTranslucent(skin)), light, overlay, Doll.HAT, 0);
            }
            // under the clothes there's only skin, and not whatever the skin's owner has drawn there
            d.colour((tone >> 16 & 255) / 255f, (tone >> 8 & 255) / 255f, (tone & 255) / 255f, 1).draw(s, to.getBuffer(RenderType.entityCutoutNoCull(Painter.folk("bare"))), light, overlay, Doll.BODY, 0);
            Painter.dress(w, d, s, to, light, overlay, swayX, swayZ, spin, head);
        }
        if (faces) {
            Painter.yours(look, d, q, s, to, light);
        }
    }

    /** The shape that a player has in here: a person's, unless they'd rather stay as they are. */
    static void shape(Doll d, AbstractClientPlayer p) {
        d.slim = "slim".equals(p.getModelName());
        d.real = com.slowburn.Conf.REAL.get();
        d.who = d.slim ? "her0" : "his0";
    }

    private static Look look(ResourceLocation skin) {
        Look c = LOOKS.get(skin);
        if (c != null) {
            return c;
        }
        Look out = new Look(0xD8A988, 4, 4, false, 2, 0x3A2A1E, 2, false);
        try {
            GlStateManager._bindTexture(Minecraft.getInstance().getTextureManager().getTexture(skin).getId());
            int w = GlStateManager._getTexLevelParameter(3553, 0, 4096), h = GlStateManager._getTexLevelParameter(3553, 0, 4097);
            if (w >= 64 && h >= 32) {
                try (NativeImage i = new NativeImage(w, h, false)) {
                    i.downloadTexture(0, false);
                    out = look(i, w / 64);
                }
            }
        } catch (RuntimeException e) {
            SlowBurn.LOG.warn("Couldn't look at a skin", e);
        }
        LOOKS.put(skin, out);
        return out;
    }

    private static Look look(NativeImage i, int k) {
        long r = 0, g = 0, b = 0;
        // the cheeks and the chin
        int[][] at = { { 9, 14 }, { 14, 14 }, { 10, 14 }, { 13, 14 }, { 11, 13 }, { 12, 13 } };
        for (int[] a : at) {
            int q = i.getPixelRGBA(a[0] * k, a[1] * k);
            r += q & 255;
            g += q >> 8 & 255;
            b += q >> 16 & 255;
        }
        int tr = (int) (r / at.length), tg = (int) (g / at.length), tb = (int) (b / at.length), top = 9, bottom = -1;
        // eyes are where the middle of the face isn't the colour of skin
        for (int y = 3; y <= 5; y++) {
            int odd = 0;
            for (int x : new int[] { 1, 2, 5, 6 }) {
                int q = i.getPixelRGBA((8 + x) * k, (8 + y) * k);
                if (Math.abs((q & 255) - tr) + Math.abs((q >> 8 & 255) - tg) + Math.abs((q >> 16 & 255) - tb) > 110) {
                    odd++;
                }
            }
            if (odd >= 3) {
                top = Math.min(top, y);
                bottom = Math.max(bottom, y);
            }
        }
        boolean mask = false;
        for (int y = 3; y < 8; y++) {
            for (int x = 1; x < 7; x++) {
                mask |= (i.getPixelRGBA((40 + x) * k, (8 + y) * k) >>> 24) > 60;
            }
        }
        int near = -1, best = 95;
        for (int j = 0; j < Painter.TONES.length; j++) {
            int c = Painter.TONES[j], far = Math.abs((c >> 16 & 255) - tr) + Math.abs((c >> 8 & 255) - tg) + Math.abs((c & 255) - tb);
            if (far < best) {
                best = far;
                near = j;
            }
        }
        // hair is what's on the top and the back of the head, unless that's skin as well
        long hr = 0, hg = 0, hb = 0;
        int hairs = 0;
        for (int x = 0; x < 16; x++) {
            int u = x < 8 ? 8 + x : 24 + x - 8, w = x < 8 ? 3 : 10;
            for (int y = 0; y < 3; y++) {
                int q = i.getPixelRGBA(u * k, (w + y) * k), o = i.getPixelRGBA((u + 32) * k, (w + y) * k);
                q = (o >>> 24) > 200 ? o : q;
                hr += q & 255;
                hg += q >> 8 & 255;
                hb += q >> 16 & 255;
                hairs++;
            }
        }
        int hair = (int) (hr / hairs) << 16 | (int) (hg / hairs) << 8 | (int) (hb / hairs);
        if (Math.abs((hair >> 16 & 255) - tr) + Math.abs((hair >> 8 & 255) - tg) + Math.abs((hair & 255) - tb) < 34) {
            hair = -1;
        }
        // eyes are blue, green or brown
        int iris = 2, lively = 24;
        for (int y = bottom < 0 ? 4 : top; y <= (bottom < 0 ? 4 : bottom); y++) {
            for (int x : new int[] { 1, 2, 5, 6 }) {
                int q = i.getPixelRGBA((8 + x) * k, (8 + y) * k), r1 = q & 255, g1 = q >> 8 & 255, b1 = q >> 16 & 255;
                if (Math.max(g1, b1) - r1 > lively) {
                    lively = Math.max(g1, b1) - r1;
                    iris = b1 >= g1 ? 1 : 0;
                }
            }
        }
        return new Look(tr << 16 | tg << 8 | tb, bottom < 0 ? 4 : top, bottom < 0 ? 4 : bottom, mask, near, hair, iris, worn(i, k, 16, 20, 24, 12, tr, tg, tb) > 0.7f && worn(i, k, 0, 20, 16, 9, tr, tg, tb) > 0.8f);
    }

    /** How much of this part of a skin, or of what's drawn over it, isn't the colour of skin. */
    private static float worn(NativeImage i, int k, int x0, int y0, int w, int h, int tr, int tg, int tb) {
        int n = 0;
        for (int x = x0; x < x0 + w; x++) {
            for (int y = y0; y < y0 + h; y++) {
                int o = i.getPixelRGBA(x * k, (y + 16) * k), q = (o >>> 24) > 200 ? o : i.getPixelRGBA(x * k, y * k);
                n += Math.abs((q & 255) - tr) + Math.abs((q >> 8 & 255) - tg) + Math.abs((q >> 16 & 255) - tb) > 75 ? 1 : 0;
            }
        }
        return n / (float) (w * h);
    }

    // ------------------------------------------------------------------ when nothing is happening but they've dressed up

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void before(RenderPlayerEvent.Pre e) {
        if (!(e.getEntity() instanceof AbstractClientPlayer p)) {
            return;
        }
        if (Stage.has(p.getId())) {
            e.setCanceled(true);
            return;
        }
        if (of(p.getId()) == null || p.isInvisible() || p.isSwimming() || p.isFallFlying() || p.isSleeping() || p.isPassenger()) {
            return;
        }
        e.setCanceled(true);
        float pt = e.getPartialTick(), age = p.tickCount + pt, body = Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot);
        POSE.clear();
        Body.stand(POSE, p.walkAnimation.position(pt), Math.min(1, p.walkAnimation.speed(pt)), age, 5, false);
        Body.look(POSE, Mth.wrapDegrees(Mth.rotLerp(pt, p.yHeadRotO, p.yHeadRot) - body), Mth.lerp(pt, p.xRotO, p.getXRot()));
        if (p.isCrouching()) {
            POSE.add(Pose.TB, 24).add(Pose.HB, -20).add(Pose.RLF, 18).add(Pose.LLF, 18).add(Pose.RK, 34).add(Pose.LK, 34).add(Pose.Y, -1.2f);
        }
        boolean right = p.getMainArm() == HumanoidArm.RIGHT;
        if (!p.getMainHandItem().isEmpty()) {
            POSE.add(right ? Pose.RAF : Pose.LAF, 12).add(right ? Pose.RE : Pose.LE, 16);
        }
        float hit = p.getAttackAnim(pt);
        if (hit > 0) {
            float k = Mth.sin(hit * Mth.PI);
            POSE.add(right ? Pose.RAF : Pose.LAF, 78 * k).add(Pose.TT, (right ? -1 : 1) * 14 * k);
        }
        PoseStack s = e.getPoseStack();
        s.pushPose();
        s.mulPose(Axis.YP.rotationDegrees(-body));
        s.scale(FolkRenderer.SIZE, FolkRenderer.SIZE, FolkRenderer.SIZE);
        shape(DOLL, p);
        DOLL.solve(POSE);
        float vx = (float) (p.getX() - p.xo), vz = (float) (p.getZ() - p.zo), a = body * Mth.DEG_TO_RAD;
        float left = vx * Mth.cos(a) + vz * Mth.sin(a), ahead = -vx * Mth.sin(a) + vz * Mth.cos(a);
        draw(p, DOLL, POSE, s, e.getMultiBufferSource(), e.getPackedLight(), LivingEntityRenderer.getOverlayCoords(p, 0), Mth.clamp(-left * 14, -2.5f, 2.5f), Mth.clamp(-ahead * 12, -2.6f, 2.6f), 0, false, true);
        item(p, right ? p.getMainHandItem() : p.getOffhandItem(), 0, s, e.getMultiBufferSource(), e.getPackedLight());
        item(p, right ? p.getOffhandItem() : p.getMainHandItem(), 1, s, e.getMultiBufferSource(), e.getPackedLight());
        s.popPose();
    }

    private static void item(AbstractClientPlayer p, ItemStack i, int hand, PoseStack s, MultiBufferSource to, int light) {
        if (i.isEmpty()) {
            return;
        }
        Doll.at(s, DOLL.lower[hand]);
        s.translate(0, -5, 0);
        s.scale(16, 16, 16);
        s.mulPose(Axis.YP.rotationDegrees(180));
        s.mulPose(Axis.XP.rotationDegrees(-90));
        s.translate(0, 0.125f, -0.02f);
        Minecraft.getInstance().getEntityRenderDispatcher().getItemInHandRenderer().renderItem(p, i, hand == 1 ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, hand == 1, s, to, light);
        s.popPose();
    }

    @SubscribeEvent
    public static void hand(RenderHandEvent e) {
        if (Stage.on()) {
            e.setCanceled(true);
        }
    }

    private You() {
    }
}
