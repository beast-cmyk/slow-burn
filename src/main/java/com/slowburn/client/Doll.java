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
        float a = (float) Math.acos(Mth.clamp(f.dot(down), -1, 1)), most = 1.25f;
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

    /** How much too far away that is, for the middle of a palm whose fingers point that way. */
    float beyond(int i, Vector3f to, Vector3f fingers) {
        Vector3f s = chest.transformPosition(new Vector3f(i == 0 ? -shoulder() : shoulder(), high(), 0));
        return new Vector3f(to).sub(new Vector3f(fingers).normalize().mul(PALM)).distance(s) - (4.45f + 5.5f - PALM - 0.1f);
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

    /** Become some of the way from another body to this one: what each of its joints does, and where its arms had got to. */
    void from(Doll o, Pose was, Pose q, float k) {
        Quaternionf[] a = { new Quaternionf(o.arm[0]), new Quaternionf(o.arm[1]) }, b = { new Quaternionf(arm[0]), new Quaternionf(arm[1]) };
        float[] c = { o.bend[0], o.bend[1], bend[0], bend[1] };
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
