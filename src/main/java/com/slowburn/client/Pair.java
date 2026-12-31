package com.slowburn.client;

import net.minecraft.util.Mth;
import org.joml.Vector3f;

/** Two bodies that have to fit together: lips that find each other, hands that end up where they're meant to. */
public final class Pair {
    public final Doll a = new Doll(), b = new Doll();
    public final Pose pa = new Pose(), pb = new Pose();
    /** How big a sixteenth is for each of them. */
    public float sa = 1, sb = 1;
    /** How much they move by themselves, besides what's written down. */
    public float stir;
    /** Which way the one who's looking has put their head, from -1 to 1. */
    public float tilt;

    /** Both stand where the middle between them is, face to face, each looking along their own +z. */
    public void solve(Clip c, float t, float much) {
        c.over(0, t, much, pa);
        c.over(1, t, much, pb);
        if (this.stir > 0) {
            float k = this.stir * Math.min(1, pa.v[Pose.PUCKER]);
            pa.v[Pose.HS] += 2.4f * k * Mth.sin(t * 0.052f) + 11 * this.tilt * k;
            pb.v[Pose.HS] += 11 * this.tilt * k + 2.0f * k * Mth.sin(t * 0.052f + 0.9f);
            pa.v[Pose.HB] += 1.6f * k * Mth.sin(t * 0.083f + 1);
            pb.v[Pose.HB] -= 1.4f * k * Mth.sin(t * 0.083f + 0.6f);
            pa.v[Pose.TB] += 0.9f * k * Mth.sin(t * 0.11f);
            pb.v[Pose.TB] += 0.8f * k * Mth.sin(t * 0.10f + 2);
        }
        a.solve(pa);
        b.solve(pb);
        float meet = Math.max(c.at(0, Clip.MEET, t), c.at(1, Clip.MEET, t)) * much;
        if (meet > 0.001f) {
            float ca = 0, cb = 0, ta = 0, tb = 0;
            // whoever's lips have parted is a little lower, and a little nearer, so that they close over the other's
            float soft = this.stir * Mth.clamp((Math.min(pa.v[Pose.PUCKER], pb.v[Pose.PUCKER]) - 0.5f) * 2, 0, 1), wa = Live.parts(t, true) * soft, wb = Live.parts(t, false) * soft;
            for (int i = 0; i < 4; i++) {
                Vector3f ma = mouth(a, pa, sa), mb = mouth(b, pb, sb);
                // the shorter one goes up on tiptoe, and the taller one gives at the knees for whatever's left
                float dy = (ma.y - mb.y + 0.17f * (wa - wb)) * meet;
                if (dy < 0) {
                    float up = Math.min(-dy, 2.1f - ta);
                    ta += up;
                    pa.v[Pose.Y] += up / sa;
                    pb.v[Pose.Y] -= (-dy - up) / sb;
                    cb += (-dy - up) / sb;
                } else {
                    float up = Math.min(dy, 2.1f - tb);
                    tb += up;
                    pb.v[Pose.Y] += up / sb;
                    pa.v[Pose.Y] -= (dy - up) / sa;
                    ca += (dy - up) / sa;
                }
                pa.v[Pose.Z] += (PRESS + 0.05f * wa - ma.z) / sa * meet;
                pb.v[Pose.Z] += (PRESS + 0.05f * wb - mb.z) / sb * meet;
                // sideways: what's right for one is left for the other
                float dx = ma.x + mb.x;
                pa.v[Pose.X] += dx / 2 / sa * meet;
                pb.v[Pose.X] += dx / 2 / sb * meet;
                a.solve(pa);
                b.solve(pb);
            }
            crouch(pa, ca);
            crouch(pb, cb);
            a.solve(pa);
            b.solve(pb);
        }
        for (int h = 0; h < 2; h++) {
            hand(c, 0, t, h, a, b, sa, sb, much);
            hand(c, 1, t, h, b, a, sb, sa, much);
        }
    }

    /** Lips are soft: each goes a little further than where they'd only just touch. */
    private static final float PRESS = 0.07f;

    private static void crouch(Pose q, float by) {
        if (by <= 0.01f) {
            return;
        }
        float d = (float) Math.toDegrees(Math.acos(Mth.clamp(1 - by / 12, 0.4f, 1)));
        q.v[Pose.RLF] += d;
        q.v[Pose.LLF] += d;
        q.v[Pose.RK] += 2 * d;
        q.v[Pose.LK] += 2 * d;
    }

    private static Vector3f mouth(Doll d, Pose q, float s) {
        float out = Mth.clamp(q.v[Pose.PUCKER], 0, 1);
        return (d.real ? d.head.transformPosition(Flesh.mouth(d.who, out)) : d.point(d.head, 0, 1.55f, 4.0f + Painter.LIP * out)).mul(s);
    }

    private static void hand(Clip c, int role, float t, int h, Doll me, Doll you, float sm, float sy, float much) {
        int from = h == 0 ? Clip.RIGHT : Clip.LEFT;
        float all = 0, x = 0, y = 0, z = 0, px = 0, py = 0, pz = 0;
        // my right hand is at -x, and touches the left side of somebody who's facing me, which is their +x
        float mine = h == 0 ? -1 : 1, theirs = -mine;
        for (int i = 0; i < Clip.HOLDS.length; i++) {
            float w = c.at(role, from + i, t);
            if (w <= 0) {
                continue;
            }
            boolean own = false;
            Vector3f p, pole = new Vector3f(mine * 0.7f, -1, -0.35f);
            switch (Clip.HOLDS[i]) {
                case "cheek" -> p = you.real ? you.point(you.head, theirs * 3.4f, 0.9f, -0.5f) : you.point(you.head, theirs * 4.5f, 1.6f, 1.4f);
                case "hair" -> p = you.real ? you.point(you.head, theirs * 2.4f, 1.0f, -4.6f) : you.point(you.head, theirs * 3.6f, 1.4f, -4.9f);
                case "waist" -> {
                    p = you.real ? you.point(you.chest, theirs * 3.3f, -0.8f, 0.2f) : you.point(you.chest, theirs * 4.6f, -1.4f, 0.4f);
                    pole.set(mine, -0.5f, -0.5f);
                }
                case "back" -> {
                    p = you.point(you.chest, theirs * 1.4f, 0.8f, you.real ? -2.8f : -2.9f);
                    pole.set(mine, -0.35f, 0);
                }
                case "round" -> {
                    // all the way: one hand high up on their back, and the other low down
                    p = you.point(you.chest, theirs * -0.5f, h == 0 ? 3.0f : 0.4f, you.real ? -2.05f : -2.6f);
                    pole.set(mine, -0.25f, -0.2f);
                }
                case "shoulder" -> {
                    p = you.real ? you.point(you.chest, theirs * 3.5f, 5.3f, 0.2f) : you.point(you.chest, theirs * 5.0f, 6.4f, 0.3f);
                    pole.set(mine, -0.8f, 0);
                }
                case "chest" -> p = you.point(you.chest, theirs * 1.6f, 3.6f, 2.7f);
                case "collar" -> p = you.point(you.chest, theirs * 1.5f, 5.0f, you.real ? 2.0f : 2.7f);
                case "low" -> {
                    own = true;
                    p = new Vector3f(mine * 6.2f, 13.2f, 0);
                }
                case "high" -> {
                    own = true;
                    p = new Vector3f(mine * 10.5f, 21.5f, 0);
                    pole.set(mine * 0.3f, -1, 0);
                }
                case "face" -> {
                    own = true;
                    p = me.point(me.head, mine * 1.0f, 1.4f, 4.9f);
                }
                case "glass" -> {
                    // flat against the inside of your screen
                    own = true;
                    p = me.point(me.head, mine * 3.3f, 1.0f, 7.4f);
                    pole.set(mine * 0.5f, -1, 0);
                }
                case "heart" -> {
                    own = true;
                    p = me.point(me.chest, 1.6f, 3.2f, 2.8f);
                }
                default -> {
                    own = true;
                    p = me.point(me.upper[h == 0 ? 2 : 3], 0, -5, me.real ? 2.1f : 2.6f);
                }
            }
            if (!own) {
                p.set(-p.x * sy / sm, p.y * sy / sm, -p.z * sy / sm);
            }
            all += w;
            x += p.x * w;
            y += p.y * w;
            z += p.z * w;
            px += pole.x * w;
            py += pole.y * w;
            pz += pole.z * w;
        }
        if (all > 0.001f) {
            me.reach(h, new Vector3f(x / all, y / all, z / all), new Vector3f(px, py, pz).normalize(), Math.min(1, all) * much);
        }
    }
}
