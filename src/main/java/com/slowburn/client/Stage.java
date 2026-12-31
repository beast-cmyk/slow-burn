package com.slowburn.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.slowburn.SlowBurn;
import com.slowburn.person.Person;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/** Everything that two bodies do together, and the camera that goes round them while they do it. */
@Mod.EventBusSubscriber(modid = SlowBurn.ID, value = Dist.CLIENT)
public final class Stage {
    static final class Scene {
        final int a, b;
        Vec3 at;
        float yaw, yawO, spin;
        Clip clip;
        String name;
        int age, turned;
        // what they were doing before, to come out of it gently
        Pair now = new Pair(), was = new Pair();
        Clip old;
        int oldAge;
        float sway, swayO;

        Scene(int a, int b) {
            this.a = a;
            this.b = b;
        }
    }

    private static final List<Scene> ALL = new ArrayList<>();
    /** How long one thing takes to become another. */
    private static final int BLEND = 9;

    // the camera
    private static Marker eye;
    private static int out;
    private static float round, far = 3.2f, high = 1.45f;

    static boolean on() {
        return eye != null;
    }

    static boolean has(int id) {
        for (Scene s : ALL) {
            if (s.a == id || s.b == id) {
                return true;
            }
        }
        return false;
    }

    /** Whether somebody's standing where the camera looks through. */
    static boolean between(Vec3 p) {
        Scene s = eye == null ? null : mine();
        if (s == null) {
            return false;
        }
        double ax = eye.getX(), az = eye.getZ(), dx = s.at.x - ax, dz = s.at.z - az, l = dx * dx + dz * dz;
        double t = l < 0.01 ? 0 : Mth.clamp(((p.x - ax) * dx + (p.z - az) * dz) / l, 0, 0.85), qx = ax + dx * t - p.x, qz = az + dz * t - p.z;
        return qx * qx + qz * qz < 1.3 * 1.3;
    }

    static Scene mine() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            for (Scene s : ALL) {
                if (s.a == mc.player.getId() || s.b == mc.player.getId()) {
                    return s;
                }
            }
        }
        return null;
    }

    static void play(CompoundTag t, boolean fresh) {
        int a = t.getInt("a"), b = t.getInt("b");
        Scene s = null;
        for (Scene o : ALL) {
            if (o.a == a && o.b == b) {
                s = o;
            }
        }
        if (s != null && !fresh) {
            return;
        }
        Clip c = Clip.get(t.getString("clip"));
        if (c == null) {
            SlowBurn.LOG.error("Nobody knows how to do {}", t.getString("clip"));
            return;
        }
        if (s == null) {
            end(a, b);
            s = new Scene(a, b);
            ALL.add(s);
            s.yaw = s.yawO = t.getFloat("yaw");
        }
        boolean moved = s.at != null && s.at.distanceToSqr(t.getDouble("x"), t.getDouble("y"), t.getDouble("z")) > 0.2;
        s.at = new Vec3(t.getDouble("x"), t.getDouble("y"), t.getDouble("z"));
        if (moved || Math.abs(Mth.wrapDegrees(t.getFloat("yaw") - s.yaw)) > 12) {
            s.yaw = s.yawO = t.getFloat("yaw");
        }
        s.spin = t.getFloat("spin");
        if (s.clip != null && !moved) {
            s.old = s.clip;
            s.oldAge = s.age;
        }
        s.clip = c;
        s.name = t.getString("clip");
        s.age = 0;
        s.turned = 0;
    }

    static void end(int a, int b) {
        ALL.removeIf(s -> s.a == a || s.b == b || s.a == b || s.b == a);
    }

    static void forget() {
        ALL.clear();
        eye = null;
    }

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        for (Scene s : ALL) {
            s.age++;
            s.oldAge++;
            s.yawO = s.yaw;
            s.yaw += s.spin;
            s.swayO = s.sway;
            s.sway += (s.spin * 0.7f - s.sway) * 0.1f;
        }
        ALL.removeIf(s -> mc.level.getEntity(s.a) == null || mc.level.getEntity(s.b) == null);
        camera(mc);
    }

    // ------------------------------------------------------------------ the camera

    private static void camera(Minecraft mc) {
        Scene s = mine();
        if (s == null) {
            if (eye != null) {
                if (mc.getCameraEntity() == eye) {
                    mc.setCameraEntity(mc.player);
                }
                eye = null;
            }
            return;
        }
        boolean start = eye == null;
        if (start) {
            eye = new Marker(EntityType.MARKER, mc.level);
            round = 0;
            out = 0;
            far = 3.4f;
            high = 1.5f;
        }
        out++;
        boolean kiss = s.name.startsWith("kiss") && !s.name.equals("kiss.hand"), dance = s.name.startsWith("dance") || s.name.equals("spin"), low = s.name.equals("sit") || s.name.equals("lean") || s.name.equals("gaze") || s.name.equals("sleep");
        float wantFar = kiss ? 1.95f : s.name.equals("close") || s.name.equals("gaze") ? 2.25f - Math.min(0.45f, s.age * 0.0016f) : s.name.equals("forehead") ? 1.9f : dance ? 3.3f : s.name.equals("kneel") ? 3.4f : 2.8f;
        float wantHigh = kiss ? 1.46f : low ? 1.12f : 1.5f;
        far += (wantFar - far) * 0.045f;
        high += (wantHigh - high) * 0.06f;
        // slowly from one side of them to the other, but always where their faces can be seen
        float want = dance ? 0 : Mth.sin(out * 0.0105f) * (kiss ? 30 : 38);
        round += (want - round) * 0.08f;
        float a = (dance ? base : s.yaw) * Mth.DEG_TO_RAD;
        if (start || !dance) {
            base = s.yaw;
        }
        float r = round * Mth.DEG_TO_RAD, x = Mth.cos(a + r), z = Mth.sin(a + r);
        Vec3 mid = s.at.add(0, low ? 0.72 : kiss ? 1.36 : dance ? 1.0 : 1.22, 0), from = mid.add(x * far, high - (low ? 0.72 : kiss ? 1.36 : dance ? 1.0 : 1.22), z * far);
        HitResult h = mc.level.clip(new ClipContext(mid.add(0, 0.2, 0), from, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, null));
        if (h.getType() != HitResult.Type.MISS) {
            from = h.getLocation().add(mid.subtract(from).normalize().scale(0.18));
        }
        Vec3 d = mid.subtract(from);
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90, pitch = (float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
        if (start) {
            eye.moveTo(from.x, from.y, from.z, yaw, pitch);
        } else {
            eye.xo = eye.xOld = eye.getX();
            eye.yo = eye.yOld = eye.getY();
            eye.zo = eye.zOld = eye.getZ();
            eye.yRotO = eye.getYRot();
            eye.xRotO = eye.getXRot();
            eye.setPos(from);
            eye.setYRot(eye.yRotO + Mth.wrapDegrees(yaw - eye.yRotO));
            eye.setXRot(pitch);
        }
        if (mc.getCameraEntity() != eye) {
            mc.setCameraEntity(eye);
        }
    }

    private static float base;

    @SubscribeEvent
    public static void view(ViewportEvent.ComputeFov e) {
        // a longer lens, for faces
        if (eye != null && e.usedConfiguredFov()) {
            e.setFOV(Mth.lerp(Math.min(1, out / 12f), e.getFOV(), 46));
        }
    }

    // ------------------------------------------------------------------ drawing them

    @SubscribeEvent
    public static void draw(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || ALL.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        MultiBufferSource.BufferSource to = mc.renderBuffers().bufferSource();
        Vec3 c = e.getCamera().getPosition();
        PoseStack p = e.getPoseStack();
        for (Scene s : ALL) {
            if (s.at.distanceToSqr(c) < 90 * 90) {
                one(mc.level, s, p, to, c, e.getPartialTick());
            }
        }
        to.endBatch();
    }

    static void one(ClientLevel level, Scene s, PoseStack p, MultiBufferSource to, Vec3 c, float pt) {
        Entity a = level.getEntity(s.a), b = level.getEntity(s.b);
        if (a == null || b == null) {
            return;
        }
        float t = s.age + pt;
        solve(s, a, b, t, pt);
        int light = LevelRenderer.getLightColor(level, BlockPos.containing(s.at.x, s.at.y + 1.2, s.at.z));
        float yaw = Mth.lerp(pt, s.yawO, s.yaw), sway = Mth.lerp(pt, s.swayO, s.sway);
        put(a, s.now.a, s.now.pa, s.now.sa, s, p, to, c, yaw, light, sway);
        put(b, s.now.b, s.now.pb, s.now.sb, s, p, to, c, yaw + 180, light, sway);
    }

    private static void put(Entity e, Doll d, Pose q, float size, Scene s, PoseStack p, MultiBufferSource to, Vec3 c, float yaw, int light, float sway) {
        p.pushPose();
        p.translate(s.at.x - c.x, s.at.y - c.y, s.at.z - c.z);
        p.mulPose(Axis.YP.rotationDegrees(-yaw));
        float k = FolkRenderer.SIZE * size;
        p.scale(k, k, k);
        float swing = sway * 1.4f;
        if (e instanceof Person w) {
            Painter.folk(w.who(), w.wear(), d, q, p, to, light, OverlayTexture.NO_OVERLAY, swing, 0, sway);
        } else if (e instanceof AbstractClientPlayer y) {
            You.draw(y, d, q, p, to, light, OverlayTexture.NO_OVERLAY, swing, 0, sway, true);
        }
        p.popPose();
    }

    private static float size(Entity e) {
        return e instanceof Person p ? p.who().tall : 1;
    }

    private static boolean slim(Entity e) {
        return e instanceof Person p ? p.who().her : e instanceof AbstractClientPlayer y && "slim".equals(y.getModelName());
    }

    private static void solve(Scene s, Entity a, Entity b, float t, float pt) {
        Pair n = s.now;
        ready(n, a, b, t);
        n.solve(s.clip, s.clip.loop ? t : Math.min(t, s.clip.ticks), 1);
        if (s.old != null && t < BLEND) {
            Pair o = s.was;
            ready(o, a, b, t);
            float ot = s.oldAge + pt;
            o.solve(s.old, s.old.loop ? ot : Math.min(ot, s.old.ticks), 1);
            float k = t / BLEND;
            k = k * k * (3 - 2 * k);
            n.a.from(o.a, o.pa, n.pa, k);
            n.b.from(o.b, o.pb, n.pb, k);
        } else if (t >= BLEND) {
            s.old = null;
        }
    }

    private static void ready(Pair n, Entity a, Entity b, float t) {
        n.sa = size(a);
        n.sb = size(b);
        n.a.slim = slim(a);
        n.b.slim = slim(b);
        breathe(n.pa, a, t);
        breathe(n.pb, b, t);
    }

    private static void breathe(Pose q, Entity e, float t) {
        q.clear();
        q.v[Pose.TB] += Mth.sin(t * 0.11f + e.getId()) * 0.8f;
        if (e instanceof Person p) {
            Body.face(q, p.mood(), p.tickCount, p.who().ordinal() * 13, p.speaking());
        } else {
            Body.blink(q, e.tickCount, 5);
        }
    }

    private Stage() {
    }
}
