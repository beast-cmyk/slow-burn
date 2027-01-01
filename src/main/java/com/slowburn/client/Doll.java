package com.slowburn.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A Minecraft body with elbows, knees and a waist, put together from an ordinary skin. It's used for the people of the town and,
 * while something is happening between you, for you. It stands on y = 0 and looks along +z, so its right is -x. Sixteenths of a block.
 */
public final class Doll {
    /** Where its parts are, counted from the ground between its feet. */
    public final Matrix4f root = new Matrix4f(), belly = new Matrix4f(), chest = new Matrix4f(), head = new Matrix4f();
    /** The upper arms and thighs (right, left, right, left), and what's below the elbow or knee. */
    public final Matrix4f[] upper = { new Matrix4f(), new Matrix4f(), new Matrix4f(), new Matrix4f() }, lower = { new Matrix4f(), new Matrix4f(), new Matrix4f(), new Matrix4f() };
    private final Quaternionf[] arm = { new Quaternionf(), new Quaternionf() };
    private final float[] bend = new float[4];
    /** How a hand lies on something: turned along the forearm (in radians), and then bent at the wrist. Nothing, if it just hangs there. */
    final float[] twist = new float[2];
    final Matrix3f[] swing = new Matrix3f[2];
    /** What each finger does, if that's been thought about; otherwise they're just closed as far as the pose says. */
    final float[][][] fingers = new float[2][][];

    float[][] fingers(int h, float[] v) {
        return fingers[h] != null ? fingers[h] : Hand.of(who).grip(v[h == 0 ? Pose.RGRIP : Pose.LGRIP]);
    }
    public boolean slim;
    /** Whether this is somebody with the shape of a person, instead of somebody made of blocks: longer legs and arms, a smaller head, a neck. */
    public boolean real;
    /** Whose shape it is, if it's somebody's. */
    public String who = "his0";

    private float lean;

    private static float rad(float d) {
        return d * Mth.DEG_TO_RAD;
    }

    /** Become somebody. */
    public Doll is(String who, boolean her) {
        this.who = who;
        this.real = true;
        this.slim = her;
        return this;
    }

    /** Work out where everything is. */
    public Doll solve(Pose q) {
        swing[0] = swing[1] = null;
        twist[0] = twist[1] = 0;
        fingers[0] = fingers[1] = null;
        float[] v = q.v;
        root.identity().translate(-v[Pose.X], v[Pose.Y], v[Pose.Z]).rotateY(rad(-v[Pose.YAW])).translate(0, real ? hips(v) : 12, 0).rotateX(rad(v[Pose.PITCH])).rotateZ(rad(v[Pose.ROLL]));
        float tb = v[Pose.TB], tt = v[Pose.TT], ts = v[Pose.TS];
        belly.set(root).rotateY(rad(-tt * 0.5f)).rotateZ(rad(ts * 0.5f)).rotateX(rad(tb * 0.55f));
        chest.set(belly).translate(0, real ? 4 : 6, 0).rotateY(rad(-tt * 0.5f)).rotateZ(rad(ts * 0.5f)).rotateX(rad(tb * 0.45f));
        head.set(chest).translate(0, real ? slim ? 7.05f : 7.1f : 6, real ? 0.72f : 0).rotateY(rad(-v[Pose.HT])).rotateX(rad(v[Pose.HB])).rotateZ(rad(v[Pose.HS]));
        if (real) {
            head.scale(slim ? 0.575f : 0.58f);
        }
        lean = Mth.clamp((float) Math.tan(rad(tb * 0.45f) / 2) * 2.2f, -1.5f, 1.5f);
        // real arms hang beside real hips
        float out = real ? 7 : 0;
        arm[0].identity().rotateZ(rad(-v[Pose.RAO] - out)).rotateX(rad(-v[Pose.RAF])).rotateY(rad(-v[Pose.RAT]));
        arm[1].identity().rotateZ(rad(v[Pose.LAO] + out)).rotateX(rad(-v[Pose.LAF])).rotateY(rad(v[Pose.LAT]));
        bend[0] = -v[Pose.RE];
        bend[1] = -v[Pose.LE];
        bend[2] = v[Pose.RK];
        bend[3] = v[Pose.LK];
        arms();
        upper[2].set(root).translate(real ? -1.76f : -1.9f, 0, 0).rotateZ(rad(-v[Pose.RLO])).rotateX(rad(-v[Pose.RLF]));
        upper[3].set(root).translate(real ? 1.76f : 1.9f, 0, 0).rotateZ(rad(v[Pose.LLO])).rotateX(rad(-v[Pose.LLF]));
        for (int i = 2; i < 4; i++) {
            lower[i].set(upper[i]).translate(0, real ? -7.1f : -6, 0).rotateX(rad(bend[i]));
        }
        return this;
    }

    private float shoulder() {
        return real ? slim ? 3.25f : 3.95f : slim ? 5.5f : 6;
    }

    private float high() {
        return real ? 4.3f : 4;
    }

    /**
     * How high the hips are. Everything they do is written down for legs of six and six: with longer ones, the feet stay where they
     * were, and it's the rest that goes up. Somebody who's lying down lies where they lay.
     */
    private static float hips(float[] v) {
        float was = -20, is = -20, fold = 0;
        for (int i = 0; i < 2; i++) {
            float t = rad(v[i == 0 ? Pose.RLF : Pose.LLF]), k = t - rad(v[i == 0 ? Pose.RK : Pose.LK]);
            was = Math.max(was, 6 * Mth.cos(t) + 6 * Mth.cos(k));
            is = Math.max(is, 7.1f * Mth.cos(t) + 6.9f * Mth.cos(k));
            fold += Math.max(0, Mth.sin(t)) / 2;
        }
        float up = Mth.cos(rad(v[Pose.PITCH]));
        return 12 + (is - was - 0.6f * fold) * up * up;
    }

    /** How high its hips are, whatever its legs do next. */
    void stand(Pose q, float high) {
        q.v[Pose.Y] = high - (real ? hips(q.v) : 12);
    }

    private float thigh() {
        return real ? 7.1f : 6;
    }

    private float shin() {
        return real ? 6.9f : 6;
    }

    /** Where the ankle of the right leg (0) or the left one (1) is, counted from the ground that the body stands on. */
    Vector3f ankle(int i) {
        return lower[i + 2].transformPosition(new Vector3f(0, -shin(), 0));
    }

    /** How high the hips can be with that foot where it is. */
    float highest(int i, Vector3f ankle, float bent) {
        Vector3f h = root.transformPosition(new Vector3f(i == 0 ? -(real ? 1.76f : 1.9f) : real ? 1.76f : 1.9f, 0, 0));
        float l = (thigh() + shin()) * (1 - 0.004f * bent), dx = h.x - ankle.x, dz = h.z - ankle.z;
        return ankle.y + (float) Math.sqrt(Math.max(1, l * l - dx * dx - dz * dz)) + root.m31() - h.y;
    }

    /** Put a foot somewhere: the hip and the knee do whatever it takes. */
    void plant(Pose q, int i, Vector3f ankle) {
        Vector3f d = root.invertAffine(new Matrix4f()).transformPosition(new Vector3f(ankle)).sub(i == 0 ? -(real ? 1.76f : 1.9f) : real ? 1.76f : 1.9f, 0, 0);
        float a = thigh(), b = shin(), out = (float) Mth.atan2(d.x, -d.y), r = (float) Math.sqrt(d.x * d.x + d.y * d.y), l = Mth.clamp((float) Math.sqrt(r * r + d.z * d.z), 3, (a + b) * 0.99999f);
        float hip = (float) (Mth.atan2(d.z, r) + Math.acos(Mth.clamp((a * a + l * l - b * b) / (2 * a * l), -1, 1))), knee = (float) (Math.PI - Math.acos(Mth.clamp((a * a + b * b - l * l) / (2 * a * b), -1, 1)));
        q.v[i == 0 ? Pose.RLO : Pose.LLO] = (i == 0 ? -1 : 1) * out * Mth.RAD_TO_DEG;
        q.v[i == 0 ? Pose.RLF : Pose.LLF] = hip * Mth.RAD_TO_DEG;
        q.v[i == 0 ? Pose.RK : Pose.LK] = knee * Mth.RAD_TO_DEG;
    }

    private void arms() {
        for (int i = 0; i < 2; i++) {
            upper[i].set(chest).translate(i == 0 ? -shoulder() : shoulder(), high(), 0).rotate(arm[i]);
            lower[i].set(upper[i]).translate(0, real ? -4.45f : -4, 0).rotateX(rad(bend[i]));
        }
    }

    /**
     * Put a hand somewhere: the palm goes to this place (counted from the same ground as the body), as far as the arm can reach, some
     * of the way from where it was. The elbow goes towards the pole, which is a direction seen from the chest.
     */
    public void reach(int i, Vector3f to, Vector3f pole, float much) {
        reach(i, to, pole, much, real ? 5.5f : 5.4f);
    }

    /** How far it is from a wrist to the middle of a palm. */
    private static final float PALM = 1.3f;

    /**
     * Lay a hand on something: the middle of the palm goes here, the palm looks the way that's given, and so do the fingers. The arm
     * takes it there by the wrist, as arms do.
     */
    void lay(int i, Vector3f to, Vector3f palm, Vector3f fingers, Vector3f pole, float much) {
        Vector3f f = new Vector3f(fingers).normalize();
        reach(i, new Vector3f(to).sub(new Vector3f(f).mul(PALM)), pole, much, 5.5f - PALM);
        Matrix4f back = lower[i].invertAffine(new Matrix4f());
        back.transformDirection(f).normalize();
        Vector3f n = back.transformDirection(new Vector3f(palm)).normalize();
        // a wrist doesn't bend further than this
        Vector3f down = new Vector3f(0, -1, 0);
        float a = (float) Math.acos(Mth.clamp(f.dot(down), -1, 1)), most = 1.38f;
        if (a > most) {
            f.lerp(down, 1 - most / a).normalize();
            a = most;
        }
        n.sub(new Vector3f(f).mul(n.dot(f)));
        if (n.lengthSquared() < 1.0E-4f) {
            return;
        }
        n.normalize();
        Quaternionf s = new Quaternionf().rotationTo(down, f);
        Vector3f x = new Quaternionf(s).invert().transform(n.mul(i == 0 ? 1 : -1));
        twist[i] = Mth.clamp((float) Mth.atan2(-x.z, x.x), -2.3f, 2.3f) * much;
        swing[i] = new Matrix3f().set(new Quaternionf().slerp(s, much));
    }

    private final Quaternionf[] kept = { new Quaternionf(), new Quaternionf() };
    private final float[] keptBend = new float[2];

    /** Remember how an arm was before it went anywhere, and go back to that. */
    void keep(int i) {
        kept[i].set(arm[i]);
        keptBend[i] = bend[i];
    }

    void again(int i) {
        arm[i].set(kept[i]);
        bend[i] = keptBend[i];
    }

    /** Where an arm begins. */
    Vector3f shoulder(int i) {
        return chest.transformPosition(new Vector3f(i == 0 ? -shoulder() : shoulder(), high(), 0));
    }

    /** How far an upper arm is turned about itself, in degrees. Sleeves and shoulders don't like much of it. */
    float wrung(int i) {
        Quaternionf q = arm[i];
        return (float) Math.toDegrees(Mth.wrapDegrees((float) Math.toDegrees(2 * Mth.atan2(q.y, q.w))) * Mth.DEG_TO_RAD);
    }

    /** How much too far away that is, for the middle of a palm whose fingers point that way. */
    float beyond(int i, Vector3f to, Vector3f fingers) {
        Vector3f s = chest.transformPosition(new Vector3f(i == 0 ? -shoulder() : shoulder(), high(), 0));
        return new Vector3f(to).sub(new Vector3f(fingers).normalize().mul(PALM)).distance(s) - (4.45f + 5.5f - PALM - 0.1f);
    }

    /** Move a wrist by this much, with the elbow about where it is. */
    void nudge(int i, Vector3f by) {
        Vector3f w = lower[i].transformPosition(new Vector3f(0, -4.2f, 0)).add(by), pole = lower[i].transformPosition(new Vector3f()).sub(shoulder(i));
        chest.invertAffine(new Matrix4f()).transformDirection(pole);
        // it's the bend that counts, and not where the whole arm goes
        reach(i, w, pole, 1, 4.2f);
    }

    private void reach(int i, Vector3f to, Vector3f pole, float much, float b) {
        if (much <= 0.001f) {
            return;
        }
        Vector3f t = chest.invertAffine(new Matrix4f()).transformPosition(new Vector3f(to)).sub(i == 0 ? -shoulder() : shoulder(), high(), 0);
        float a = real ? 4.45f : 4, d = Mth.clamp(t.length(), 2.2f, a + b - 0.05f);
        t.normalize();
        float at = (a * a - b * b + d * d) / (2 * d), out = (float) Math.sqrt(Math.max(0, a * a - at * at));
        Vector3f side = new Vector3f(pole).sub(new Vector3f(t).mul(pole.dot(t)));
        if (side.lengthSquared() < 1.0E-4f) {
            side.set(0, -1, 0).sub(new Vector3f(t).mul(-t.y));
        }
        side.normalize();
        Vector3f elbow = new Vector3f(t).mul(at).add(new Vector3f(side).mul(out)), up = new Vector3f(elbow).normalize(), fore = new Vector3f(t).mul(d).sub(elbow).normalize();
        // the arm hangs along -y and folds forward, towards its own +z
        Vector3f y = new Vector3f(up).negate(), z = new Vector3f(fore).sub(new Vector3f(up).mul(fore.dot(up)));
        if (z.lengthSquared() < 1.0E-5f) {
            z.set(side).negate();
        }
        z.normalize();
        Vector3f x = new Vector3f(y).cross(z);
        Quaternionf q = new Quaternionf().setFromNormalized(new Matrix3f(x, y, z));
        float fold = (float) Math.toDegrees(Math.acos(Mth.clamp(fore.dot(up), -1, 1)));
        arm[i].slerp(q, much);
        bend[i] = Mth.lerp(much, bend[i], -fold);
        arms();
    }

    // ------------------------------------------------------------------ nobody's arm is in one place now and in another the next moment

    /** What an arm was to do a moment ago, and how far it still is from that. */
    private static final class Still {
        Quaternionf arm, lie;
        float bend, twist;
        float[][] fingers;
        final Quaternionf armOff = new Quaternionf(), lieOff = new Quaternionf();
        float bendOff, twistOff, since = 99;
        /** How quickly it was going, in a tick. */
        Vector3f armWay = new Vector3f(), lieWay = new Vector3f();
        float bendWay, twistWay;
        boolean fresh;
        float[][] fingersWay = new float[Hand.FINGERS][4];
        float[][] fingersOff;
    }

    private Still[][] still = new Still[2][2];
    /** Which way round an elbow went a moment ago, and which way it goes now: it stays with that for as long as there's no need to change. */
    final float[] turn = { Float.NaN, Float.NaN }, turned = { Float.NaN, Float.NaN };
    /** And how far a hand had to go out of its way for it. */
    final Vector3f[] aside = new Vector3f[2], gone = new Vector3f[2];

    /** How much of that it still has, by now. */
    float keeps(float now) {
        float dt = now - clock[0];
        return clock[0] < 0 || dt < 0 || dt > 8 ? 0 : (float) Math.exp(-dt * 0.5f);
    }
    private final float[] clock = { -1, -1 };
    private static final float[] SETTLE = { 6, 3 };

    /** The turn that takes one to the other: round what, and how many degrees. */
    private static Vector3f between(Quaternionf from, Quaternionf to) {
        Quaternionf d = new Quaternionf(to).mul(new Quaternionf(from).conjugate());
        float l = (float) Math.sqrt(d.x * d.x + d.y * d.y + d.z * d.z), a = (float) Math.toDegrees(2 * Mth.atan2(l, Math.abs(d.w)));
        return l < 1.0E-7f ? new Vector3f() : new Vector3f(d.x, d.y, d.z).mul((d.w < 0 ? -a : a) / l);
    }

    /** Go on as somebody else who was just like this. */
    void recall(Doll o) {
        trail = o.trail;
        o.trail = new Trail[2];
        trailed = o.trailed < 0 ? -1 : 0;
        o.trailed = -1;
        still = o.still;
        o.still = new Still[2][2];
        for (int i = 0; i < 2; i++) {
            // for them it begins again from nothing
            clock[i] = o.clock[i] < 0 ? -1 : 0;
            o.clock[i] = -1;
        }
        for (int i = 0; i < 2; i++) {
            turn[i] = o.turn[i];
            o.turn[i] = Float.NaN;
            aside[i] = o.aside[i];
            o.aside[i] = null;
        }
    }

    /** There's often more than one way round something for an arm. When it changes its mind, it goes there; it isn't there all at once. */
    void steady(Pose q, float now, int stage) {
        float dt = now - clock[stage];
        if (clock[stage] < 0 || dt < 0 || dt > 8) {
            still[stage] = new Still[2];
            dt = 0;
            if (stage == 0) {
                turn[0] = turn[1] = Float.NaN;
                aside[0] = aside[1] = null;
            }
        }
        clock[stage] = now;
        for (int i = 0; i < 2; i++) {
            if (stage > 0) {
                continue;
            }
            if (dt > 0 || Float.isNaN(turn[i])) {
                turn[i] = turned[i];
                aside[i] = gone[i];
            }
        }
        for (int i = 0; i < 2; i++) {
            Quaternionf lie = swing[i] == null ? new Quaternionf() : new Quaternionf().setFromNormalized(swing[i]);
            float[][] f = fingers(i, q.v);
            Still s = still[stage][i], n = new Still();
            n.arm = new Quaternionf(arm[i]);
            n.lie = new Quaternionf(lie);
            n.bend = bend[i];
            n.twist = twist[i];
            n.fingers = f;
            if (s != null) {
                n.since = s.since + dt;
                n.armOff.set(s.armOff);
                n.lieOff.set(s.lieOff);
                n.bendOff = s.bendOff;
                n.twistOff = s.twistOff;
                n.fingersOff = s.fingersOff;
                // somebody who moves quickly goes on moving quickly; what comes out of nowhere is something else
                Vector3f by = between(s.arm, n.arm), wrist = between(s.lie, lie);
                float fold = n.bend - s.bend, roll = (n.twist - s.twist) * Mth.RAD_TO_DEG, worst = 0;
                float[][] way = new float[Hand.FINGERS][4];
                for (int k = 0; k < Hand.FINGERS; k++) {
                    for (int e = 0; e < 4; e++) {
                        way[k][e] = (f[k][e] - s.fingers[k][e]) * Mth.RAD_TO_DEG;
                        worst = Math.max(worst, Math.abs(way[k][e] - s.fingersWay[k][e] * dt));
                    }
                }
                boolean jumped = s.fresh
                        // just after that, all there is to go by is how quick an arm can be
                        ? by.length() > 2 + 14 * dt || Math.abs(fold) > 2 + 18 * dt || wrist.length() > 3 + 22 * dt || Math.abs(roll) > 3 + 22 * dt || worst(way) > 5 + 30 * dt
                        : new Vector3f(by).sub(new Vector3f(s.armWay).mul(dt)).length() > 0.9f + 2.5f * dt || Math.abs(fold - s.bendWay * dt) > 1.3f + 3.5f * dt || new Vector3f(wrist).sub(new Vector3f(s.lieWay).mul(dt)).length() > 1.8f + 4.5f * dt || Math.abs(roll - s.twistWay * dt) > 2 + 5 * dt || worst > 3.5f + 8 * dt;
                n.fresh = jumped || s.fresh && dt <= 0.01f;
                n.armWay = s.armWay;
                n.lieWay = s.lieWay;
                n.bendWay = s.bendWay;
                n.twistWay = s.twistWay;
                n.fingersWay = s.fingersWay;
                if (!jumped && dt > 0.01f) {
                    n.armWay = by.div(dt);
                    n.lieWay = wrist.div(dt);
                    n.bendWay = fold / dt;
                    n.twistWay = roll / dt;
                    for (float[] o : way) {
                        for (int e = 0; e < 4; e++) {
                            o[e] /= dt;
                        }
                    }
                    n.fingersWay = way;
                }
                if (jumped) {
                    // from where it was seen last
                    float k = left(s.since, stage);
                    n.armOff.set(new Quaternionf().slerp(s.armOff, k).mul(s.arm).mul(new Quaternionf(n.arm).conjugate()));
                    n.lieOff.set(new Quaternionf().slerp(s.lieOff, k).mul(s.lie).mul(new Quaternionf(lie).conjugate()));
                    n.bendOff = s.bend + s.bendOff * k - n.bend;
                    n.twistOff = s.twist + s.twistOff * k - n.twist;
                    n.fingersOff = new float[Hand.FINGERS][4];
                    for (int j = 0; j < Hand.FINGERS; j++) {
                        for (int e = 0; e < 4; e++) {
                            n.fingersOff[j][e] = s.fingers[j][e] + (s.fingersOff == null ? 0 : s.fingersOff[j][e] * k) - f[j][e];
                        }
                    }
                    n.since = 0;
                }
            }
            still[stage][i] = n;
            float k = left(n.since, stage);
            if (k <= 0) {
                continue;
            }
            arm[i].set(new Quaternionf().slerp(n.armOff, k).mul(n.arm)).normalize();
            bend[i] = n.bend + n.bendOff * k;
            twist[i] = n.twist + n.twistOff * k;
            swing[i] = new Matrix3f().set(new Quaternionf().slerp(n.lieOff, k).mul(n.lie).normalize());
            if (n.fingersOff != null) {
                fingers[i] = new float[Hand.FINGERS][4];
                for (int j = 0; j < Hand.FINGERS; j++) {
                    for (int e = 0; e < 4; e++) {
                        fingers[i][j][e] = f[j][e] + n.fingersOff[j][e] * k;
                    }
                }
            }
        }
        arms();
    }

    /** What's seen of an arm is always a little behind what it's been told, as it is with everything that weighs something. */
    private static final class Trail {
        final Quaternionf[] arm = new Quaternionf[2], lie = new Quaternionf[2];
        final float[] bend = new float[2], twist = new float[2];
        final float[][][] fingers = new float[2][][];
    }

    private Trail[] trail = new Trail[2];
    private float trailed = -1;

    /** Soft, but not late: and not at all for hands that are locked together. */
    void follow(Pose q, float now, boolean[] locked) {
        float dt = now - trailed;
        if (trailed < 0 || dt < 0 || dt > 8) {
            trail = new Trail[2];
            dt = 0;
        }
        trailed = now;
        for (int i = 0; i < 2; i++) {
            Quaternionf lie = swing[i] == null ? new Quaternionf() : new Quaternionf().setFromNormalized(swing[i]);
            float[][] f = fingers(i, q.v);
            Trail t = trail[i];
            boolean fresh = t == null;
            if (fresh) {
                t = trail[i] = new Trail();
            }
            float k = fresh || locked[i] ? 1 : 1 - (float) Math.exp(-dt / 1.25f), kf = fresh ? 1 : locked[i] ? 1 - (float) Math.exp(-dt / 0.6f) : 1 - (float) Math.exp(-dt / 1.9f);
            Quaternionf a = arm[i];
            float b = bend[i], w = twist[i];
            for (int n = 0; n < 2; n++) {
                // twice, so that it also starts softly
                t.arm[n] = fresh ? new Quaternionf(a) : t.arm[n].slerp(a, k).normalize();
                t.lie[n] = fresh ? new Quaternionf(lie) : t.lie[n].slerp(lie, k).normalize();
                t.bend[n] = fresh ? b : Mth.lerp(k, t.bend[n], b);
                t.twist[n] = fresh ? w : Mth.lerp(k, t.twist[n], w);
                t.fingers[n] = fresh ? Hand.mix(f, f, 0) : Hand.mix(t.fingers[n], f, kf);
                a = t.arm[n];
                lie = t.lie[n];
                b = t.bend[n];
                w = t.twist[n];
                f = t.fingers[n];
            }
            arm[i].set(a);
            bend[i] = b;
            twist[i] = w;
            swing[i] = new Matrix3f().set(new Quaternionf(lie));
            fingers[i] = f;
        }
        arms();
    }

    private static float worst(float[][] way) {
        float o = 0;
        for (float[] f : way) {
            for (float e : f) {
                o = Math.max(o, Math.abs(e));
            }
        }
        return o;
    }

    private static float left(float since, int stage) {
        float k = Mth.clamp(since / SETTLE[stage], 0, 1);
        return 1 - k * k * (3 - 2 * k);
    }

    /** Become some of the way from another body to this one: what each of its joints does, and where its arms had got to. */
    void from(Doll o, Pose was, Pose q, float k) {
        Quaternionf[] a = { new Quaternionf(o.arm[0]), new Quaternionf(o.arm[1]) }, b = { new Quaternionf(arm[0]), new Quaternionf(arm[1]) };
        float[] c = { o.bend[0], o.bend[1], bend[0], bend[1] };
        float[][][] hold = new float[2][][];
        for (int i = 0; i < 2; i++) {
            hold[i] = o.fingers[i] == null && fingers[i] == null ? null : Hand.mix(o.fingers(i, was.v), fingers(i, q.v), k);
        }
        Pose m = new Pose().set(was).mix(q, k);
        q.set(m);
        Matrix3f[] w = new Matrix3f[2];
        float[] e = new float[2];
        for (int i = 0; i < 2; i++) {
            // and how their hands were lying
            Quaternionf f = o.swing[i] == null ? new Quaternionf() : new Quaternionf().setFromNormalized(o.swing[i]), g = swing[i] == null ? new Quaternionf() : new Quaternionf().setFromNormalized(swing[i]);
            w[i] = o.swing[i] == null && swing[i] == null ? null : new Matrix3f().set(f.slerp(g, k));
            e[i] = Mth.lerp(k, o.twist[i], twist[i]);
        }
        solve(m);
        for (int i = 0; i < 2; i++) {
            swing[i] = w[i];
            twist[i] = e[i];
            fingers[i] = hold[i];
        }
        for (int i = 0; i < 2; i++) {
            arm[i].set(a[i]).slerp(b[i], k);
            bend[i] = Mth.lerp(k, c[i], c[i + 2]);
        }
        arms();
    }

    /** How far an elbow or a knee is bent, in degrees. */
    float bend(int i) {
        return bend[i];
    }

    /** Some place on the body, counted from the ground it stands on. */
    public Vector3f point(Matrix4f part, float x, float y, float z) {
        return part.transformPosition(new Vector3f(x, y, z));
    }

    // ------------------------------------------------------------------ drawing

    private VertexConsumer to;
    private int light, overlay;
    private float r = 1, g = 1, b = 1, a = 1, fat;

    public Doll colour(float r, float g, float b, float a) {
        this.r = r;
        this.g = g;
        this.b = b;
        this.a = a;
        return this;
    }

    /** Which parts of the skin to draw. */
    public static final int HEAD = 1, HAT = 2, BODY = 4, JACKET = 8;

    public void draw(PoseStack p, VertexConsumer to, int light, int overlay, int what, float fat) {
        this.to = to;
        this.light = light;
        this.overlay = overlay;
        for (int layer = 0; layer < 2; layer++) {
            if ((what & (layer == 0 ? BODY : JACKET)) != 0) {
                this.fat = fat + layer * 0.25f;
                int dv = layer * 16;
                at(p, belly);
                float c = lean, f = this.fat;
                quads(p, -4 - f + 0.01f, 4 + f - 0.01f, -2 - f + 0.01f, 2 + f - 0.01f, 6.4f - c, 6.4f + c, -f, -f, 16, 16 + dv, 8, 4, 6, 12, false, true);
                p.popPose();
                at(p, chest);
                quads(p, -4 - f, 4 + f, -2 - f, 2 + f, 6 + f, 6 + f, c, -c, 16, 16 + dv, 8, 4, 0, 6, true, false);
                p.popPose();
                float w = slim ? 1.5f : 2;
                limb(p, 0, w, 40, 16 + dv);
                limb(p, 1, w, 32 + layer * 16, 48);
                limb(p, 2, 2, 0, 16 + dv);
                limb(p, 3, 2, 16 - layer * 16, 48);
            }
            if ((what & (layer == 0 ? HEAD : HAT)) != 0) {
                this.fat = fat + layer * 0.5f;
                at(p, head);
                box(p, -4, 0, -4, 4, 8, 4, layer * 32, 0, 8, 8, 0, 8, true, true);
                p.popPose();
            }
        }
    }

    /** Go to a part of the body. The caller has to pop. */
    public static void at(PoseStack p, Matrix4f m) {
        p.pushPose();
        p.last().pose().mul(m);
        p.last().normal().mul(new Matrix3f(m).scale(1 / (float) Math.sqrt(m.m00() * m.m00() + m.m01() * m.m01() + m.m02() * m.m02())));
    }

    /** An arm or a leg. Both halves are cut along the slant of the bend, so there's no gap in the elbow. */
    private void limb(PoseStack p, int i, float w, int u, int v) {
        float top = i < 2 ? 2 : 0, mid = top - 6, cut = Mth.clamp((float) Math.tan(rad(bend[i]) / 2) * (2 + fat), -2.6f, 2.6f);
        int wide = w < 2 ? 3 : 4;
        at(p, upper[i]);
        quads(p, -w - fat, w + fat, -2 - fat, 2 + fat, top + fat, top + fat, mid - cut, mid + cut, u, v, wide, 4, 0, 6, true, false);
        p.popPose();
        at(p, lower[i]);
        quads(p, -w - fat, w + fat, -2 - fat, 2 + fat, cut, -cut, -6 - fat, -6 - fat, u, v, wide, 4, 6, 12, false, true);
        p.popPose();
    }

    /** A box with a slanted top or bottom: tf and tb are the heights of its top at the front and the back, bf and bb of its bottom. */
    private void quads(PoseStack p, float x0, float x1, float z0, float z1, float tf, float tb, float bf, float bb, int u, int v, int w, int d, int r0, int r1, boolean top, boolean bottom) {
        float vt = v + d + r0, vb = v + d + r1;
        side(p, x0, tb, z0, x0, bb, z0, x0, bf, z1, x0, tf, z1, u, vt, u + d, vb, -1, 0, 0);
        side(p, x0, tf, z1, x0, bf, z1, x1, bf, z1, x1, tf, z1, u + d, vt, u + d + w, vb, 0, 0, 1);
        side(p, x1, tf, z1, x1, bf, z1, x1, bb, z0, x1, tb, z0, u + d + w, vt, u + d + w + d, vb, 1, 0, 0);
        side(p, x1, tb, z0, x1, bb, z0, x0, bb, z0, x0, tb, z0, u + d + w + d, vt, u + d + w + d + w, vb, 0, 0, -1);
        if (top) {
            side(p, x0, tb, z0, x0, tf, z1, x1, tf, z1, x1, tb, z0, u + d, v, u + d + w, v + d, 0, 1, 0);
        }
        if (bottom) {
            side(p, x0, bf, z1, x0, bb, z0, x1, bb, z0, x1, bf, z1, u + d + w, v, u + d + w + w, v + d, 0, -1, 0);
        }
    }

    private void box(PoseStack p, float x0, float y0, float z0, float x1, float y1, float z1, int u, int v, int w, int d, int r0, int r1, boolean top, boolean bottom) {
        float hi = y1 + (top ? fat : 0), lo = y0 - (bottom ? fat : 0);
        quads(p, x0 - fat, x1 + fat, z0 - fat, z1 + fat, hi, hi, lo, lo, u, v, w, d, r0, r1, top, bottom);
    }

    private void side(PoseStack p, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz, float u0, float v0, float u1, float v1, float nx, float ny, float nz) {
        Matrix4f m = p.last().pose();
        Matrix3f n = p.last().normal();
        put(m, n, ax, ay, az, u0, v0, nx, ny, nz);
        put(m, n, bx, by, bz, u0, v1, nx, ny, nz);
        put(m, n, cx, cy, cz, u1, v1, nx, ny, nz);
        put(m, n, dx, dy, dz, u1, v0, nx, ny, nz);
    }

    private void put(Matrix4f m, Matrix3f n, float x, float y, float z, float u, float v, float nx, float ny, float nz) {
        to.vertex(m, x, y, z).color(r, g, b, a).uv(u / 64, v / 64).overlayCoords(overlay).uv2(light).normal(n, nx, ny, nz).endVertex();
    }
}
