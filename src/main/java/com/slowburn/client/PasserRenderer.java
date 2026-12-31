package com.slowburn.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.slowburn.world.Passer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The people in the street. From far off they're simpler than they are from close by. */
public final class PasserRenderer extends EntityRenderer<Passer> {
    private final Doll doll = new Doll();
    private final Pose pose = new Pose();

    PasserRenderer(EntityRendererProvider.Context c) {
        super(c);
        this.shadowRadius = 0.36f;
    }

    @Override
    public ResourceLocation getTextureLocation(Passer p) {
        return Painter.folk("bare");
    }

    @Override
    public void render(Passer p, float yaw, float pt, PoseStack s, MultiBufferSource to, int light) {
        if (Stage.between(p.position())) {
            return;
        }
        int seed = p.seed();
        boolean her = (seed & 1) == 0;
        float age = p.tickCount + pt, much = Math.min(1, p.walkAnimation.speed(pt)), swing = p.walkAnimation.position(pt);
        Pose q = this.pose;
        q.clear();
        Body.stand(q, swing, much, age, seed & 127, her);
        Body.face(q, p.mood(), age, seed & 127);
        Clip c = p.doing.isEmpty() ? null : Clip.get(p.doing);
        if (c != null) {
            float t = p.tickCount - p.doingSince + pt;
            c.over(0, t, Mth.clamp(t / 8, 0, 1), q);
        }
        Vec3 cam = this.entityRenderDispatcher.camera.getPosition(), at = p.getPosition(pt);
        double far = cam.distanceToSqr(at.x, at.y + 1.6, at.z);
        s.pushPose();
        s.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot)));
        float k = FolkRenderer.SIZE * (her ? 0.93f + (seed >> 23 & 15) * 0.004f : 0.98f + (seed >> 23 & 15) * 0.004f);
        s.scale(k, k, k);
        this.doll.is(Painter.face(seed), her);
        this.doll.solve(q);
        Painter.lod = Painter.lod(far, true);
        if (Painter.lod < 2) {
            Live.face(p.getId(), q, age);
        }
        Painter.stranger(seed, this.doll, q, s, to, light, OverlayTexture.NO_OVERLAY, 0, Mth.clamp(-much * 1.6f, -2, 0));
        Painter.lod = 0;
        s.popPose();
        super.render(p, yaw, pt, s, to, light);
    }
}
