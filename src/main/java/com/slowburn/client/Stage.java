package com.slowburn.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.slowburn.SlowBurn;
import com.slowburn.person.Person;
import net.minecraft.client.CameraType;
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
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** Everything that two bodies do together, seen through your own eyes, or by a camera that goes round them if you'd rather watch. */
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
        int oldAge, silent;
        float sway, swayO;
        // a kiss answers: how far you've leant into it, and how far they've come after you. In sixteenths, towards them
        float lean, leanO, follow, followO, tilt, tiltO;
        // and one that's yours, and the one that it was until a moment ago
        Lead lead, led;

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

    /** Through your own eyes, or from outside. */
    static boolean inside = true;
    // how it's seen from the inside: which way the head is tilted, how wide the eyes see, how far they've closed
    private static float roll, rollO, wide, wideO, shut, shutO, lookX, lookY, wasX, wasY;
    private static int closed;
    private static CameraType before;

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
        if (s != null) {
            s.silent = 0;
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
            s.was.recall(s.now);
        }
        s.led = s.lead;
        if (s.lead != null) {
            s.lead.over();
        }
        boolean was = s.name != null && s.name.startsWith("kiss");
        s.clip = c;
        s.name = t.getString("clip");
        s.lead = s.name.equals("kiss.yours") && s == mine() ? new Lead(was) : null;
        s.age = 0;
        s.turned = 0;
    }

    /**
     * The smallest move of your hand is a move of your mouth. Lean in, and they give a little, and then they press back; draw away, and
     * your lips cling for a moment, and then they come after you; put your head to one side, and so do they.
     */
    private static void answer(Scene s, float dx, float dy, boolean kiss) {
        s.leanO = s.lean;
        s.followO = s.follow;
        s.tiltO = s.tilt;
        if (!kiss) {
            s.lean *= 0.8f;
            s.follow *= 0.8f;
            s.tilt *= 0.8f;
            return;
        }
        float by = Mth.clamp(-dy * 0.055f, -0.5f, 0.5f), far = s.lean - s.follow;
        // the nearer you are, the less there is left to go
        by *= by > 0 ? Mth.clamp(1 - far / 0.55f, 0.06f, 1) : Mth.clamp(1 + far / 1.5f, 0.12f, 1);
        s.lean = Mth.clamp(s.lean + by, -1.7f, 0.9f) * 0.985f;
        s.follow += (s.lean - s.follow) * 0.085f;
        s.tilt = Mth.clamp(s.tilt + dx * 0.02f, -1, 1) * 0.975f;
    }

    private static float told;

    /** Round you go, both of you, if there's room to. */
    private static void turn(Minecraft mc, Scene s) {
        float by = s.lead.turning;
        if (Math.abs(by) > 0.05f) {
            float a = (s.yaw + by) * Mth.DEG_TO_RAD;
            Vec3 f = new Vec3(-Mth.sin(a) * 0.42, 0, Mth.cos(a) * 0.42);
            if (room(mc, s.at.add(f)) && room(mc, s.at.subtract(f))) {
                s.yaw += by;
                s.lead.round(mc, by);
            } else {
                s.lead.turning = 0;
            }
        }
        if (s.age < 3) {
            told = s.yaw;
        } else if (s.age % 8 == 0 && Math.abs(s.yaw - told) > 3) {
            told = s.yaw;
            Keys.ask(com.slowburn.net.AskMsg.TURN, Math.floorMod(Math.round(s.yaw), 360));
        }
    }

    private static boolean room(Minecraft mc, Vec3 v) {
        return mc.level.noCollision(null, new net.minecraft.world.phys.AABB(v.x - 0.24, v.y + 0.6, v.z - 0.24, v.x + 0.24, v.y + 1.7, v.z + 0.24));
    }

    /** How hard your lips are on theirs because of what you're doing: under nothing when you're drawing away. */
    static float given(Scene s) {
        return s.lean - s.follow;
    }

    static void end(int a, int b) {
        ALL.removeIf(s -> {
            boolean it = s.a == a || s.b == b || s.a == b || s.b == a;
            if (it && s.lead != null) {
                s.lead.over();
            }
            return it;
        });
    }

    static void forget() {
        ALL.forEach(s -> {
            if (s.lead != null) {
                s.lead.over();
            }
        });
        ALL.clear();
        leave(Minecraft.getInstance());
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
        // the server says every few seconds that it's still going on. If it doesn't, it isn't
        ALL.stream().filter(s -> ++s.silent > 400).toList().forEach(s -> end(s.a, s.b));
        ALL.removeIf(s -> mc.level.getEntity(s.a) == null || mc.level.getEntity(s.b) == null);
        camera(mc);
        Wall.tick(mc, mine());
    }

    // ------------------------------------------------------------------ the camera

    private static void camera(Minecraft mc) {
        Scene s = mine();
        if (s == null) {
            leave(mc);
            return;
        }
        boolean start = eye == null;
        if (start) {
            eye = new Marker(EntityType.MARKER, mc.level);
            round = 0;
            out = 0;
            far = 3.4f;
            high = 1.5f;
            before = mc.options.getCameraType();
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            Vec3 from = mc.player.getEyePosition();
            eye.moveTo(from.x, from.y, from.z, mc.player.getYRot(), mc.player.getXRot());
            roll = rollO = shut = shutO = lookX = lookY = 0;
            wide = wideO = 70;
            closed = 0;
            wasX = mc.player.getYRot();
            wasY = mc.player.getXRot();
            Keys.outside();
        }
        out++;
        if (s.lead != null) {
            s.lead.tick(mc);
            turn(mc, s);
            s.lead.taught();
            wasX = mc.player.getYRot();
            wasY = mc.player.getXRot();
        }
        if (inside) {
            inside(mc, s);
            return;
        }
        shut = shutO = roll = rollO = 0;
        s.lean = s.leanO = s.follow = s.followO = s.tilt = s.tiltO = 0;
        boolean kiss = kiss(s), dance = s.name.startsWith("dance") || s.name.equals("spin"), low = s.name.equals("sit") || s.name.equals("lean") || s.name.equals("gaze") || s.name.equals("sleep");
        float wantFar = s.lead != null || s.name.equals("almost") ? 1.5f : kiss ? 1.95f : s.name.equals("close") || s.name.equals("gaze") ? 2.25f - Math.min(0.45f, s.age * 0.0016f) : s.name.equals("forehead") ? 1.9f : dance ? 3.3f : s.name.equals("kneel") ? 3.4f : 2.8f;
        float wantHigh = s.lead != null ? 1.54f : kiss ? 1.46f : low ? 1.12f : 1.5f;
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
        move(mc, from, yaw, pitch, start || flipped);
        flipped = false;
    }

    private static boolean flipped;

    /** The other way of looking at it, from now on. */
    static void flip() {
        inside = !inside;
        flipped = true;
        lookX = lookY = 0;
    }

    private static void leave(Minecraft mc) {
        if (eye != null) {
            if (mc.getCameraEntity() == eye) {
                mc.setCameraEntity(mc.player);
            }
            if (before != null) {
                mc.options.setCameraType(before);
            }
            eye = null;
        }
        shut = shutO = 0;
    }

    private static void move(Minecraft mc, Vec3 to, float yaw, float pitch, boolean now) {
        if (now) {
            eye.moveTo(to.x, to.y, to.z, yaw, pitch);
        } else {
            eye.xo = eye.xOld = eye.getX();
            eye.yo = eye.yOld = eye.getY();
            eye.zo = eye.zOld = eye.getZ();
            eye.yRotO = eye.getYRot();
            eye.xRotO = eye.getXRot();
            eye.setPos(to);
            eye.setYRot(eye.yRotO + Mth.wrapDegrees(yaw - eye.yRotO));
            eye.setXRot(pitch);
        }
        if (mc.getCameraEntity() != eye) {
            mc.setCameraEntity(eye);
        }
    }

    // ------------------------------------------------------------------ through your own eyes

    /** Where somebody's eyes are, where they're looking, and which way is up for them. */
    record Sight(Vec3 at, Vec3 ahead, Vec3 up) {
        float yaw() {
            return (float) (Mth.atan2(this.ahead.z, this.ahead.x) * Mth.RAD_TO_DEG) - 90;
        }

        float pitch() {
            return (float) -(Mth.atan2(this.ahead.y, Math.sqrt(this.ahead.x * this.ahead.x + this.ahead.z * this.ahead.z)) * Mth.RAD_TO_DEG);
        }

        /** How far the head has gone over to its right. */
        float roll() {
            Vec3 right = this.ahead.cross(new Vec3(0, 1, 0));
            if (right.lengthSqr() < 1.0E-4) {
                return 0;
            }
            right = right.normalize();
            return (float) (Mth.atan2(this.up.dot(right), this.up.dot(right.cross(this.ahead))) * Mth.RAD_TO_DEG);
        }
    }

    static boolean kiss(Scene s) {
        return s.name.startsWith("kiss") && !s.name.equals("kiss.hand") || s.name.equals("almost");
    }

    /** What one of them sees, when both have been put where they belong. */
    static Sight sight(Scene s, boolean first, float yaw) {
        return sight(s, first, yaw, 1);
    }

    /** At them: how much of your attention they've got, and how much of it is on whatever the two of you are looking at. */
    static Sight sight(Scene s, boolean first, float yaw, float at_) {
        Doll me = first ? s.now.a : s.now.b, you = first ? s.now.b : s.now.a;
        float mine = first ? s.now.sa : s.now.sb, theirs = first ? s.now.sb : s.now.sa, my = first ? yaw : yaw + 180, your = my + 180;
        Vec3 at = world(s, me.point(me.head, 0, 4.1f, 0), mine, my), face = world(s, you.point(you.head, 0, 3.3f, 3.6f), theirs, your);
        Vec3 ahead = turn(me.head.transformDirection(new Vector3f(0, 0, 1)).normalize(), my), up = turn(me.head.transformDirection(new Vector3f(0, 1, 0)).normalize(), my), to = face.subtract(at);
        if (s.lead != null) {
            return yours(s, me, you, mine, theirs, my, your, ahead, up);
        }
        // from where eyes really are, a face that's this close is nothing but a nose
        double near = to.length(), back = Mth.clamp((kiss(s) ? 0.34 : 0.39) - near, 0, s.name.startsWith("near.") ? 0.07 : 0.26);
        to = to.normalize();
        at = at.subtract(to.scale(back));
        // and nobody looks out from inside somebody else's hair
        Vec3 head = world(s, you.point(you.head, 0, 4.2f, -0.6f), theirs, your), off = at.subtract(head);
        if (off.length() < 0.37) {
            // to the side rather than up
            off = new Vec3(off.x, off.y * 0.4, off.z);
            at = head.add(off.lengthSqr() < 1.0E-4 ? new Vec3(0, 0.37, 0) : off.normalize().scale(0.37));
            to = face.subtract(at).normalize();
        }
        if (kiss(s) && !s.name.equals("kiss.forehead")) {
            // when lips meet, so do faces. you're where your own eyes are, so what you see is theirs: lips are further down than anybody can look
            Vec3 my_ = world(s, me.head.transformPosition(Flesh.mouth(me.who, 1)), mine, my), your_ = world(s, you.head.transformPosition(Flesh.mouth(you.who, 1)), theirs, your);
            double w = Mth.clamp((0.30 - my_.distanceTo(your_)) / 0.24, 0, 1);
            w = w * w * (3 - 2 * w);
            Vec3 on = ahead.subtract(turn(you.head.transformDirection(new Vector3f(0, 0, 1)).normalize(), your)).normalize(), over = up.subtract(on.scale(up.dot(on))).normalize();
            Vec3 near_ = my_.add(your_).scale(0.5).subtract(on.scale(0.120 - 0.024 * Wall.press(s, s.age))).add(over.scale(0.092 - 0.006 * Wall.press(s, s.age))).add(on.scale(s.lean * 0.0586)).add(0, s.name.equals("kiss.slow") ? 0.013 * Wall.chest(s.age) : 0, 0), eyes = world(s, you.point(you.head, 0, 4.3f, 3.6f), theirs, your);
            at = at.add(near_.subtract(at).scale(w));
            to = face.add(eyes.subtract(face).scale(w)).subtract(at).normalize();
            return new Sight(at, to, up);
        }
        if (s.name.equals("forehead")) {
            // so near that there's nothing but their closed eyes
            Vec3 on = turn(new Vector3f(0, 0, 1), my), eyes = world(s, you.point(you.head, 0, 3.5f, 3.4f), theirs, your);
            at = eyes.subtract(on.scale(0.19)).add(0, 0.045, 0);
            return new Sight(at, eyes.subtract(at).normalize(), up);
        }
        if (s.name.startsWith("hug")) {
            // over their shoulder, with their hair at the edge of it
            Vec3 on = turn(new Vector3f(0, 0, 1), my), right = on.cross(new Vec3(0, 1, 0));
            if (s.name.equals("hug.held")) {
                // your cheek against their hair, and your eyes down over their shoulder, to where your own arms are. When they breathe in, so do you
                Vec3 beside = head.add(right.scale(0.21)).add(on.scale(0.03)).add(0, 0.10 + 0.022 * Wall.breath(s.age), 0);
                return new Sight(beside, on.add(right.scale(-0.55)).add(0, -0.95, 0).normalize(), up);
            }
            return new Sight(at, on.add(right.scale(head.subtract(at).dot(right) > 0 ? -0.3 : 0.3)).add(0, -0.1, 0).normalize(), up);
        }
        if (s.name.equals("glass")) {
            // your screen is a hand's breadth in front of theirs
            at = face.add(turn(new Vector3f(0, 0, 1), your).scale(0.44)).add(0, 0.02, 0);
            return new Sight(at, face.subtract(at).normalize(), new Vec3(0, 1, 0));
        }
        // your eyes find theirs, unless their head's on your shoulder and there's nothing there to find
        double dot = ahead.dot(to), k = Mth.clamp((dot - 0.35) / 0.4, 0, 1);
        k = Math.max(k * k * (3 - 2 * k) * 0.92, switch (s.name) {
            case "sit" -> 0.62 * at_;
            case "lean" -> 0.36 * at_;
            case "umbrella" -> 0.42;
            case "sleep" -> 0.3;
            default -> 0;
        });
        Vec3 look = ahead.scale(1 - k).add(to.scale(k)).normalize();
        if (s.name.equals("hands")) {
            // at them, and at what your hands are doing
            Vec3 held = s.at.add(0, 21.8f * FolkRenderer.SIZE, 0).subtract(at).normalize();
            look = look.add(held.subtract(look).scale(0.18 + 0.12 * Mth.sin(s.age * 0.035f))).normalize();
        }
        if (s.name.startsWith("near.")) {
            // it's their face that you look at
            look = new Vec3(look.x, Math.max(look.y, -0.2), look.z).normalize();
        }
        if (s.name.equals("kiss.forehead")) {
            // into their hair, and not down past it
            look = new Vec3(look.x, Math.max(look.y, -0.16), look.z).normalize();
        }
        return new Sight(at, look, up);
    }

    /** Your eyes are where your mouth has taken them. */
    private static Sight yours(Scene s, Doll me, Doll you, float mine, float theirs, float my, float your, Vec3 ahead, Vec3 up) {
        float[] l = s.now.lead;
        Vec3 mouth = world(s, me.head.transformPosition(Flesh.mouth(me.who, 1)), mine, my), eyes = world(s, you.point(you.head, 0, 3.9f, 3.4f), theirs, your), lips = world(s, you.point(you.head, 0, 1.9f, 4.2f), theirs, your);
        Vec3 over = up.subtract(ahead.scale(up.dot(ahead))).normalize();
        float press = Lead.on(l) * l[Lead.LIPS], near = Mth.clamp(1.3f - l[Lead.GAP] * 0.5f, 0, 1), off = Mth.clamp((float) Math.hypot(l[Lead.X], l[Lead.Y]) / 2.4f, 0, 1);
        Vec3 at = mouth.subtract(ahead.scale(0.112 - 0.016 * press)).add(over.scale(0.094 - 0.005 * press));
        // not through their hair, or into the bridge of their nose
        Vec3 head = world(s, you.point(you.head, 0, 3.6f, 0), theirs, your), away = at.subtract(head);
        double least = 0.245;
        if (away.length() < least) {
            at = head.add(away.normalize().scale(least));
        }
        // what you look at: their eyes, or their mouth when there's something between you, or whatever of them you're kissing
        Vec3 spot = world(s, you.head.transformPosition(new Vector3f(l[Lead.X] * 0.55f, 3.7f + l[Lead.Y] * 0.35f + 2.4f * Mth.clamp(l[Lead.Y] / 1.5f - 2, 0, 1), 3.2f)), theirs, your), face = eyes.add(lips.subtract(eyes).scale(0.45 * (1 - near)));
        Vec3 to = face.add(spot.subtract(face).scale(off * near));
        return new Sight(at, to.subtract(at).normalize(), up);
    }

    /** Where on the screen the place is that your mouth would go to. */
    static float[] seen(Lead by, float[] l, float pt, int w, int h) {
        Scene s = mine();
        if (s == null || s.lead != by || eye == null || s.now.lead == null) {
            return null;
        }
        boolean first = s.a == Minecraft.getInstance().player.getId();
        Doll you = first ? s.now.b : s.now.a;
        float y = Flesh.mouth(you.who, 0.3f).y + l[Lead.Y], yaw = Mth.lerp(pt, eye.yRotO, eye.getYRot()) * Mth.DEG_TO_RAD, pitch = Mth.lerp(pt, eye.xRotO, eye.getXRot()) * Mth.DEG_TO_RAD, lean = Mth.lerp(pt, rollO, roll) * Mth.DEG_TO_RAD;
        Vec3 at = new Vec3(Mth.lerp(pt, eye.xo, eye.getX()), Mth.lerp(pt, eye.yo, eye.getY()), Mth.lerp(pt, eye.zo, eye.getZ())), p = world(s, you.head.transformPosition(new Vector3f(l[Lead.X], y, Flesh.relief(you.who, l[Lead.X], y)[0])), first ? s.now.sb : s.now.sa, first ? s.yaw + 180 : s.yaw).subtract(at);
        Vec3 f = new Vec3(-Mth.sin(yaw) * Mth.cos(pitch), -Mth.sin(pitch), Mth.cos(yaw) * Mth.cos(pitch)), r = f.cross(new Vec3(0, 1, 0)).normalize(), u = r.cross(f);
        double z = p.dot(f), x = p.dot(r), v = p.dot(u), k = h / 2.0 / Math.tan(Math.toRadians(Mth.lerp(pt, wideO, wide)) / 2), c = Mth.cos(lean), n = Mth.sin(lean);
        return z < 0.05 ? null : new float[] { (float) (w / 2.0 + (x * c - v * n) / z * k), (float) (h / 2.0 - (v * c + x * n) / z * k) };
    }

    private static Vec3 turn(Vector3f v, float yaw) {
        v.rotateY(-yaw * Mth.DEG_TO_RAD);
        return new Vec3(v.x, v.y, v.z);
    }

    private static Vec3 world(Scene s, Vector3f v, float size, float yaw) {
        return s.at.add(turn(v.mul(FolkRenderer.SIZE * size), yaw));
    }

    private static void inside(Minecraft mc, Scene s) {
        Entity a = mc.level.getEntity(s.a), b = mc.level.getEntity(s.b);
        if (a == null || b == null) {
            return;
        }
        boolean first = s.a == mc.player.getId(), kiss = kiss(s), dance = s.name.startsWith("dance") || s.name.equals("spin");
        // where everything will be when the next picture is drawn
        s.now.peek = s.was.peek = true;
        solve(s, a, b, s.age + 1, 1);
        s.now.peek = s.was.peek = false;
        // side by side: at the view, and at them, and at the view again. Always at them when they're speaking
        boolean view = s.name.equals("sit") || s.name.equals("lean");
        float want = !view || Live.talks(first ? s.b : s.a) ? 1 : s.age < 60 ? 0 : 0.5f - 0.5f * Mth.cos((s.age - 60) * 0.026f);
        glance += (want - glance) * 0.07f;
        Sight v = sight(s, first, s.yaw, glance);
        Pose q = first ? s.now.pa : s.now.pb;
        // you can look round a bit, and your eyes come back by themselves
        float dx = Mth.wrapDegrees(mc.player.getYRot() - wasX), dy = mc.player.getXRot() - wasY;
        wasX = mc.player.getYRot();
        wasY = mc.player.getXRot();
        if (out > 6 && Math.abs(dx) < 45 && !dance) {
            lookX = Mth.clamp(lookX + dx, -55, 55);
            lookY = Mth.clamp(lookY + dy, -35, 35);
        }
        boolean lips = kiss && !s.name.equals("kiss.forehead") && s.lead == null;
        answer(s, out > 6 && Math.abs(dx) < 45 ? dx : 0, out > 6 ? dy : 0, lips);
        if (lips) {
            // here it isn't your eyes that move, and there's always room for your hand to go on
            lookX *= 0.55f;
            lookY *= 0.55f;
            mc.player.setXRot(wasY * 0.9f);
            wasY = mc.player.getXRot();
        }
        // that last step can be taken with the same hand
        towards = Hud.isNear() ? Mth.clamp(towards * 0.985f + (out > 6 ? Mth.clamp(-dy, -12, 12) * 0.02f : 0), 0, 1.1f) : 0;
        if (towards >= 1 && Hud.ripe()) {
            towards = 0.4f;
            Keys.ask(com.slowburn.net.AskMsg.KISS, 0);
            apart = 0;
        }
        // and the other way: away from them, at the last moment
        apart = s.name.equals("almost") && s.age > 24 ? Mth.clamp(apart * 0.97f + Mth.clamp(dy, -12, 12) * 0.02f, 0, 1.1f) : 0;
        if (apart >= 1) {
            apart = 0;
            Keys.ask(com.slowburn.net.AskMsg.LEAVE, 0);
        }
        lookX *= kiss ? 0.86f : 0.965f;
        lookY *= kiss ? 0.86f : 0.965f;
        float yaw = v.yaw() + lookX, pitch = Mth.clamp(v.pitch() + lookY, -80, 80), lean = v.roll() * (kiss ? 0.4f : 0.7f), k = Math.min(1, out / 13f);
        k = k * k * (3 - 2 * k);
        // eyes don't jump: they get there
        float quick = flipped || dance ? 1 : 0.3f + 0.4f * k;
        float toYaw = eye.getYRot() + Mth.wrapDegrees(yaw - eye.getYRot()) * quick, toPitch = Mth.lerp(quick, eye.getXRot(), pitch);
        Vec3 want_ = v.at().add(v.ahead().scale(0.09 * towards)), was = eye.position(), to = out < 14 ? was.add(want_.subtract(was).scale(k)) : want_;
        boolean far = was.distanceToSqr(to) > 9;
        move(mc, to, far ? yaw : toYaw, far ? pitch : toPitch, far || flipped);
        rollO = roll;
        roll += (lean - roll) * 0.35f;
        wideO = wide;
        wide += ((s.lead != null ? 69 - 11 * Mth.clamp(s.now.lead[Lead.GAP] * 0.4f, 0, 1) - 4 * Math.min(1, s.now.lead[Lead.GRAB] + s.now.lead[Lead.FACE] + s.now.lead[Lead.GONE]) : kiss ? 69 : s.name.startsWith("dine") ? 46 : s.name.equals("glass") || s.name.equals("look") ? 60 : Hud.isNear() ? 58 - Math.min(8, s.age * 0.02f) : 66) - wide) * 0.08f;
        lids(s, q, kiss);
        flipped = false;
    }

    /** Your eyes close when you're kissed, and open again for a moment, because you want to see it. */
    private static void lids(Scene s, Pose q, boolean kiss) {
        float lid = q.v[Pose.LID], want = 0;
        if (s.lead != null) {
            // only as much as they'd do by themselves
            want = 0.04f + 0.20f * s.lead.warm();
            shutO = shut;
            shut += (want - shut) * 0.15f;
            return;
        }
        closed = lid > 0.72f ? closed + 1 : 0;
        if (closed > 4) {
            int n = closed % 120;
            want = s.name.equals("near.peck") ? 0.85f : s.name.equals("kiss.slow") ? s.age > Wall.DARK && s.age < Wall.OPEN ? 1 : 0.24f * Wall.press(s.age) : s.name.equals("hug.held") ? 0.10f + 0.24f * Wall.breath(s.age) : kiss ? closed < 11 || n > 111 ? 1 : 0.04f + 0.16f * Wall.press(s, s.age) : n > 100 ? 0.9f : 0.2f;
        } else if (lid > 0.28f && lid <= 0.72f) {
            want = 0.1f;
        }
        shutO = shut;
        shut += (want - shut) * (want > shut ? 0.2f : 0.11f);
    }

    /** How far your eyes have closed. */
    static float shut(float pt) {
        return eye == null || !inside ? 0 : Mth.lerp(pt, shutO, shut);
    }

    @SubscribeEvent
    public static void angles(ViewportEvent.ComputeCameraAngles e) {
        if (eye != null && inside) {
            e.setRoll(e.getRoll() + Mth.lerp((float) e.getPartialTick(), rollO, roll));
        }
    }

    private static float base, glance, towards, apart;

    @SubscribeEvent
    public static void view(ViewportEvent.ComputeFov e) {
        // a longer lens, for faces
        if (eye != null && e.usedConfiguredFov()) {
            float pt = (float) e.getPartialTick();
            e.setFOV(Mth.lerp(Math.min(1, out / 12f), e.getFOV(), inside ? Mth.lerp(pt, wideO, wide) - Hud.beat * 1.6f : 46));
        }
    }

    // ------------------------------------------------------------------ drawing them

    @SubscribeEvent
    public static void draw(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }
        Painter.frame();
        if (ALL.isEmpty()) {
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
        alive(s, a, b, t, pt);
        int light = LevelRenderer.getLightColor(level, BlockPos.containing(s.at.x, s.at.y + 1.2, s.at.z));
        float yaw = Mth.lerp(pt, s.yawO, s.yaw), sway = Mth.lerp(pt, s.swayO, s.sway);
        float mine = Mth.lerp(pt, s.leanO, s.lean), theirs = Mth.lerp(pt, s.followO, s.follow);
        boolean first = own(a);
        // both of them count from where you are towards them
        slide(p, yaw + (first ? 0 : 180), first ? mine : theirs, () -> put(a, s.now.a, s.now.pa, s.now.sa, s, p, to, c, yaw, light, sway + 0.55f * s.now.swish));
        slide(p, yaw + (first ? 0 : 180), first ? theirs : mine, () -> put(b, s.now.b, s.now.pb, s.now.sb, s, p, to, c, yaw + 180, light, sway - 0.55f * s.now.swish));
    }

    /** Eyes that find each other, or look at a mouth; and lips that aren't still when they're kissed. */
    static void alive(Scene s, Entity a, Entity b, float t, float pt) {
        Pair n = s.now;
        boolean kiss = kiss(s);
        for (int i = 0; i < 2; i++) {
            Doll me = i == 0 ? n.a : n.b, you = i == 0 ? n.b : n.a;
            Pose q = i == 0 ? n.pa : n.pb;
            Entity e = i == 0 ? a : b;
            float mine = i == 0 ? n.sa : n.sb, theirs = i == 0 ? n.sb : n.sa;
            if (q.v[Pose.LID] < 0.75f) {
                Vector3f p = you.point(you.head, q.v[Pose.GY] < -0.5f ? 0 : i == 0 ? -1.2f : 1.2f, q.v[Pose.GY] < -0.5f ? 1.5f : 4, 4);
                Live.look(q, me.head, new Vector3f(-p.x * theirs / mine, p.y * theirs / mine, -p.z * theirs / mine), 0.92f);
            }
            if (s.lead == null && kiss && !s.name.equals("almost")) {
                Live.kiss(q, t, i == 0);
                float g = given(s) * (e instanceof Person ? 1 : 0);
                if (g > 0) {
                    // what you do goes over their face
                    q.v[Pose.BROW] += 0.9f * g;
                    q.v[Pose.FROWN] -= 0.9f * g;
                    q.v[Pose.BLUSH] = Math.min(1.2f, q.v[Pose.BLUSH] + 0.4f * g);
                } else if (g < -0.45f) {
                    // where have you gone?
                    q.v[Pose.LID] = Mth.lerp(Math.min(1, (-g - 0.45f) * 1.6f), q.v[Pose.LID], 0.42f);
                }
            }
            if (e instanceof Person) {
                Live.face(e.getId(), q, e.tickCount + pt);
            }
        }
    }

    private static void slide(PoseStack p, float yaw, float by, Runnable what) {
        if (Math.abs(by) < 0.001f) {
            what.run();
            return;
        }
        Vec3 v = turn(new Vector3f(0, 0, by * 0.0586f), yaw);
        p.pushPose();
        p.translate(v.x, v.y, v.z);
        what.run();
        p.popPose();
    }

    private static void put(Entity e, Doll d, Pose q, float size, Scene s, PoseStack p, MultiBufferSource to, Vec3 c, float yaw, int light, float sway) {
        p.pushPose();
        p.translate(s.at.x - c.x, s.at.y - c.y, s.at.z - c.z);
        p.mulPose(Axis.YP.rotationDegrees(-yaw));
        float k = FolkRenderer.SIZE * size;
        p.scale(k, k, k);
        float swing = sway * 1.4f;
        if (e instanceof Person w) {
            Locks.combs = s.lead == null ? null : hands(s.now.lead);
            Painter.folk(w.who(), w.wear(), d, q, p, to, light, OverlayTexture.NO_OVERLAY, swing, 0, sway);
            Locks.combs = null;
        } else if (e instanceof AbstractClientPlayer y) {
            // nobody sees their own head
            boolean yours = own(y);
            You.draw(y, d, q, p, to, light, OverlayTexture.NO_OVERLAY, swing, 0, sway, !yours, !yours);
        }
        p.popPose();
    }

    /** What your hands do to their hair. */
    static float[][] hands(float[] l) {
        int n = 0;
        float[][] o = new float[2][];
        for (int h = 0; h < 2; h++) {
            float k = l[Lead.THERE + h * Lead.HAND];
            if (k > 0.05f) {
                Vector3f p = Lead.hand(l, h), g = Lead.drag(l, h);
                o[n++] = new float[] { p.x * 0.97f, p.y, p.z * 0.97f, g.x * k, g.y * k, g.z * k, 2.3f, k * (0.10f + 0.30f * l[Lead.GRIP + h * Lead.HAND]) };
            }
        }
        return n == 0 ? null : java.util.Arrays.copyOf(o, n);
    }

    private static float size(Entity e) {
        return e instanceof Person p ? p.who().tall : 1;
    }

    private static boolean slim(Entity e) {
        return e instanceof Person p ? p.who().her : e instanceof AbstractClientPlayer y && "slim".equals(y.getModelName());
    }

    private static void solve(Scene s, Entity a, Entity b, float t, float pt) {
        Pair n = s.now;
        n.stir = s.was.stir = kiss(s) ? 1 : 0;
        n.tilt = s.was.tilt = Mth.lerp(Math.min(1, pt), s.tiltO, s.tilt);
        ready(n, a, b, t);
        boolean first = s.a == Minecraft.getInstance().player.getId();
        n.lead = s.lead == null ? null : s.lead.at(Math.min(1, pt));
        n.leads = s.was.leads = first;
        s.was.lead = s.led == null ? null : s.led.at(1);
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
        } else if (t >= BLEND && !n.peek) {
            s.old = null;
        }
    }

    private static void ready(Pair n, Entity a, Entity b, float t) {
        n.sa = size(a);
        n.sb = size(b);
        n.a.slim = slim(a);
        n.b.slim = slim(b);
        shape(n.a, a);
        shape(n.b, b);
        n.clock = t;
        breathe(n.pa, a, t);
        breathe(n.pb, b, t);
    }

    private static void shape(Doll d, Entity e) {
        if (e instanceof Person p) {
            d.is(p.who().id(), p.who().her);
        } else if (e instanceof AbstractClientPlayer y) {
            You.shape(d, y);
        }
    }

    /** Whether this is you, and you're looking out of your own eyes. */
    private static boolean own(Entity e) {
        return eye != null && inside && e == Minecraft.getInstance().player;
    }

    private static void breathe(Pose q, Entity e, float t) {
        q.clear();
        q.v[Pose.TB] += Mth.sin(t * 0.11f + e.getId()) * 0.8f;
        if (e instanceof Person p) {
            Body.face(q, p.mood(), t, p.who().ordinal() * 13);
            Live.talk(e.getId(), q, t, false);
        } else {
            Body.blink(q, t, 5);
        }
    }

    private Stage() {
    }
}
