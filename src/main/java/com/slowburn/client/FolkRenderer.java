package com.slowburn.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.slowburn.person.Person;
import com.slowburn.person.Who;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The people of the town. */
final class FolkRenderer extends EntityRenderer<Person> {
    private final Doll doll = new Doll();
    private final Pose pose = new Pose();
    static final float SIZE = 0.9375f / 16;

    FolkRenderer(EntityRendererProvider.Context c) {
        super(c);
        this.shadowRadius = 0.42f;
    }

    @Override
    public ResourceLocation getTextureLocation(Person p) {
        return Painter.folk("skin_" + p.who().id());
    }

    @Override
    public void render(Person p, float yaw, float pt, PoseStack s, MultiBufferSource to, int light) {
        if (Stage.has(p.getId()) || Stage.between(p.position())) {
            return;
        }
        Who w = p.who();
        pose(p, pt, this.pose);
        s.pushPose();
        s.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot)));
        float k = SIZE * w.tall;
        s.scale(k, k, k);
        this.doll.is(w.id(), w.her);
        this.doll.solve(this.pose);
        Vec3 c = this.entityRenderDispatcher.camera.getPosition(), at = p.getPosition(pt);
        double far = c.distanceToSqr(at.x, at.y + 1.6, at.z);
        Painter.lod = Painter.lod(far, false);
        if (far < 49 && p.mood().up == 0 && this.pose.v[Pose.LID] < 0.7f) {
            // they look at you, and not just towards you
            float a = Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot) * Mth.DEG_TO_RAD, x = (float) (c.x - at.x), z = (float) (c.z - at.z);
            Live.look(this.pose, this.doll.head, new org.joml.Vector3f(x * Mth.cos(a) + z * Mth.sin(a), (float) (c.y - at.y), -x * Mth.sin(a) + z * Mth.cos(a)).div(k), 0.9f);
        }
        Live.face(p.getId(), this.pose, p.tickCount + pt);
        Painter.folk(w, p.wear(), this.doll, this.pose, s, to, light, LivingEntityRenderer.getOverlayCoords(p, 0), p.swayX, p.swayZ, p.spin);
        Painter.lod = 0;
        s.popPose();
        super.render(p, yaw, pt, s, to, light);
    }

    static void pose(Person p, float pt, Pose q) {
        float age = p.tickCount + pt, much = Math.min(1, p.walkAnimation.speed(pt)), swing = p.walkAnimation.position(pt);
        int seed = p.who().ordinal() * 13;
        q.clear();
        boolean busy = !p.doing.isEmpty() || p.speaking() || !p.getMainHandItem().isEmpty();
        Body.stand(q, swing, much, age, seed, p.who().her, Body.way(p.who()), !busy);
        Body.turn(q, Mth.lerp(pt, p.stepO, p.step), p.stepping, p.spin, p.start);
        Body.look(q, Mth.wrapDegrees(Mth.rotLerp(pt, p.yHeadRotO, p.yHeadRot) - Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot)), Mth.lerp(pt, p.xRotO, p.getXRot()));
        Body.face(q, p.mood(), age, seed);
        Clip c = p.doing.isEmpty() ? null : Clip.get(p.doing);
        if (c != null) {
            float t = p.tickCount - p.doingSince + pt;
            c.over(0, t, Mth.clamp(t / 8, 0, 1) * (1 - Math.min(1, much * 2)), q);
        }
        Live.talk(p.getId(), q, age, c == null && much < 0.05f && p.getMainHandItem().isEmpty());
        float hit = p.getAttackAnim(pt);
        if (hit > 0) {
            q.v[Pose.RAF] = 130 - 100 * hit;
            q.v[Pose.TB] += 10 * Mth.sin(hit * Mth.PI);
        }
    }

    @Override
    protected boolean shouldShowName(Person p) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        return !Stage.on() && !Hud.talking && (mc.crosshairPickEntity == p || mc.player != null && p.distanceToSqr(mc.player) < 9);
    }
}
