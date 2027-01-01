package com.slowburn.client;

import net.minecraft.util.Mth;
import org.joml.Matrix4f;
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
    /** What the one who leads is doing, if somebody does; and whether that's the first of them. */
    float[] lead;
    boolean leads;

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
        if (this.lead != null) {
            lead(t);
        }
        float meet = this.lead != null ? 0 : Math.max(c.at(0, Clip.MEET, t), c.at(1, Clip.MEET, t)) * much;
        if (meet > 0.001f) {
            float ca = 0, cb = 0, ta = 0, tb = 0;
            // whoever's lips have parted is a little lower, and a little nearer, so that they close over the other's
            float soft = this.stir * Mth.clamp((Math.min(pa.v[Pose.PUCKER], pb.v[Pose.PUCKER]) - 0.5f) * 2, 0, 1), wa = Live.parts(t, true) * soft, wb = Live.parts(t, false) * soft;
            float gap = Math.max(c.at(0, Clip.GAP, t), c.at(1, Clip.GAP, t)) / 2;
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
                pa.v[Pose.Z] += (PRESS + 0.05f * wa - gap - ma.z) / sa * meet;
                pb.v[Pose.Z] += (PRESS + 0.05f * wb - gap - mb.z) / sb * meet;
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
        if (this.lead == null) {
            float ka = c.at(0, Clip.ONTO, t) * much, kb = c.at(1, Clip.ONTO, t) * much;
            if (Math.min(ka, kb) > 0.001f) {
                brows(Math.min(ka, kb));
            } else {
                onto(ka, a, b, pa, pb, sa, sb);
                onto(kb, b, a, pb, pa, sb, sa);
            }
        }
        for (int h = 0; h < 2; h++) {
            hand(c, 0, t, h, a, b, pa, sa, sb, much, this.lead != null && this.leads ? this.lead : null);
            hand(c, 1, t, h, b, a, pb, sb, sa, much, this.lead != null && !this.leads ? this.lead : null);
        }
    }

    /** Two foreheads, resting on each other. */
    private void brows(float k) {
        if (!a.real || !b.real) {
            return;
        }
        float ca = 0, cb = 0;
        for (int i = 0; i < 4; i++) {
            Vector3f fa = brow(a, sa), fb = brow(b, sb);
            float dy = (fa.y - fb.y) * k, up = Math.min(Math.abs(dy), 1.2f - Math.max(pa.v[Pose.Y], pb.v[Pose.Y]));
            up = Math.max(0, up);
            float down = Math.abs(dy) - up;
            if (dy < 0) {
                pa.v[Pose.Y] += up / sa;
                pb.v[Pose.Y] -= down / sb;
                cb += down / sb;
            } else {
                pb.v[Pose.Y] += up / sb;
                pa.v[Pose.Y] -= down / sa;
                ca += down / sa;
            }
            pa.v[Pose.Z] -= fa.z * k / sa;
            pb.v[Pose.Z] -= fb.z * k / sb;
            pa.v[Pose.X] += fa.x * k / sa;
            pb.v[Pose.X] += fb.x * k / sb;
            a.solve(pa);
            b.solve(pb);
        }
        crouch(pa, ca);
        crouch(pb, cb);
        a.solve(pa);
        b.solve(pb);
    }

    private static Vector3f brow(Doll d, float s) {
        float y = Flesh.mouth(d.who, 0).y + 4.4f;
        return d.head.transformPosition(new Vector3f(0, y, Flesh.relief(d.who, 0, y)[0] + 0.02f)).mul(s);
    }

    /** A mouth on a forehead. */
    private static void onto(float k, Doll me, Doll you, Pose q, Pose o, float mine, float theirs) {
        if (k <= 0.001f || !me.real || !you.real) {
            return;
        }
        float up = 0, sink = 0, y = Flesh.mouth(you.who, 0).y + 4.5f;
        for (int i = 0; i < 4; i++) {
            Vector3f to = you.head.transformPosition(new Vector3f(0, y, Flesh.relief(you.who, 0, y)[0] + 0.05f)).mul(theirs), m = mouth(me, q, mine);
            float dy = (to.y - m.y) * k, high = Mth.clamp(dy, -sink * mine, (2.2f - up) * mine) / mine;
            q.v[Pose.X] += (m.x + to.x) * k / mine;
            q.v[Pose.Z] += (-to.z - m.z) * k / mine;
            if (dy > 0) {
                // up on your toes
                up += high;
                q.v[Pose.Y] += high;
            } else {
                sink -= dy / mine;
                q.v[Pose.Y] += dy / mine;
            }
            me.solve(q);
        }
        crouch(q, sink);
        me.solve(q);
    }

    /** Lips are soft: each goes a little further than where they'd only just touch. */
    private static final float PRESS = 0.07f;

    /** They stand where they are, and turn their head to you; and you go to where your mouth is going. */
    private void lead(float t) {
        float[] l = this.lead;
        Doll me = this.leads ? a : b, you = this.leads ? b : a;
        Pose q = this.leads ? pa : pb, o = this.leads ? pb : pa;
        float mine = this.leads ? sa : sb, theirs = this.leads ? sb : sa, on = Lead.on(l), lips = Lead.lips(l);
        Lead.face(q, l, true, t);
        Lead.face(o, l, false, t);
        // their lips, when they only look at you, are in the middle between you
        o.v[Pose.HT] = o.v[Pose.HS] = o.v[Pose.HB] = 0;
        you.solve(o);
        o.v[Pose.Z] += (PRESS - mouth(you, o, theirs).z) / theirs;
        Lead.head(o, l, t);
        you.solve(o);
        float up = 0, down = 0, rise = 0, sink = 0;
        for (int i = 0; i < 6; i++) {
            Vector3f pout = Flesh.mouth(you.who, Mth.clamp(o.v[Pose.PUCKER], 0, 1));
            float[] r = Flesh.relief(you.who, l[Lead.X], pout.y + l[Lead.Y]);
            // lips are softer than the rest of a face, and further out
            float z = Mth.lerp(lips, r[0] + 0.06f, pout.z), nx = Mth.lerp(lips, r[1], r[1] * 0.3f), ny = Mth.lerp(lips, r[2], 0), nz = r[3], far = Math.max(-0.10f, l[Lead.GAP] - 0.10f) / 0.58f;
            Vector3f n = you.head.transformDirection(new Vector3f(nx, ny, nz)).normalize(), to = you.head.transformPosition(new Vector3f(l[Lead.X] + nx * far, pout.y + l[Lead.Y] + ny * far, z + nz * far)).mul(theirs);
            // from their side of it to yours, and the way to look there
            to.set(-to.x, to.y, -to.z);
            float yaw = (float) Math.toDegrees(Mth.atan2(n.x, Math.max(0.05f, n.z))), pitch = (float) Math.toDegrees(Math.asin(Mth.clamp(-n.y, -1, 1)));
            q.v[Pose.HT] = Mth.clamp(-yaw * 0.72f, -42, 42) + 14 * l[Lead.TILT] * lips;
            q.v[Pose.TT] = Mth.clamp(-yaw * 0.25f, -16, 16);
            q.v[Pose.HB] = -pitch * 0.75f - q.v[Pose.TB] * 0.55f * (1 - 0.5f * lips);
            q.v[Pose.HS] = 15 * l[Lead.TILT] * Math.max(lips, 0.55f);
            me.solve(q);
            Vector3f m = mouth(me, q, mine);
            q.v[Pose.X] += (m.x - to.x) / mine;
            q.v[Pose.Z] += (to.z - m.z) / mine;
            float dy = to.y - m.y + 0.10f * lips * on * (l[Lead.THEIRS] - l[Lead.LIPS]);
            if (dy > 0) {
                // give back what you've bent, then go up on your toes, and then it's their turn to bend
                float k = Math.min(dy, down);
                down -= k;
                dy -= k;
                k = Math.min(dy, 2.2f - up);
                up += k;
                dy -= k;
                sink += dy;
            } else {
                dy = -dy;
                float k = Math.min(dy, sink);
                sink -= k;
                dy -= k;
                k = Math.min(dy, up);
                up -= k;
                dy -= k;
                k = Math.min(dy, 1.6f - rise);
                rise += k;
                dy -= k;
                down += dy;
            }
            q.v[Pose.Y] = (up - down) / mine;
            o.v[Pose.Y] = (rise - sink) / theirs;
            you.solve(o);
        }
        // and both of you a little this way, or that way
        float along = 2.4f * l[Lead.ALONG];
        q.v[Pose.Z] += along / mine;
        o.v[Pose.Z] -= along / theirs;
        crouch(q, down / mine);
        crouch(o, sink / theirs);
        a.solve(pa);
        b.solve(pb);
        q.v[Pose.RGRIP] = l[Lead.THERE] * (10 + 48 * l[Lead.GRIP]);
        q.v[Pose.LGRIP] = l[Lead.THERE + Lead.HAND] * (10 + 48 * l[Lead.GRIP + Lead.HAND]);
    }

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

    /** How far fingers are closed, for everything that a hand can hold on to. In the order that they're written in. */
    private static final float[] GRIPS = { 16, 34, 16, 38, 34, 8, 74, 10, 78, 20, 14, 30, -6, 16, 12, 40, 30 };

    /** From where a hand would like to be on somebody's back or shoulder, to where it goes if that's too far: the place, what the palm looks at, and where the fingers point. */
    private static Vector3f[] round(String hold, float f, float side, int h) {
        if (hold.equals("shoulder")) {
            return new Vector3f[] { new Vector3f(side * Mth.lerp(f, 3.5f, 3.7f), Mth.lerp(f, 5.45f, 4.7f), Mth.lerp(f, 0.2f, 1.5f)), new Vector3f(-side * 0.3f, Mth.lerp(f, -1, -0.3f), -0.8f * f), new Vector3f(side * 0.1f, Mth.lerp(f, 0.1f, 1), Mth.lerp(f, -1, -0.15f)) };
        }
        boolean back = hold.equals("back");
        float a = Mth.lerp(f, back ? 25 : -9, 90) * Mth.DEG_TO_RAD, s = Mth.sin(a), c = Mth.cos(a), y = Mth.lerp(f, back ? 0.8f : h == 0 ? 3.0f : 0.4f, back ? -0.4f : h == 0 ? 1.0f : -0.4f);
        return new Vector3f[] { new Vector3f(side * 3.35f * s, y, 0.2f - (back ? 3.3f : 2.75f) * c), new Vector3f(-side * s, 0, c), new Vector3f(-side * c, Mth.lerp(f, 0.32f, 0.15f), -s) };
    }

    private static void hand(Clip c, int role, float t, int h, Doll me, Doll you, Pose q_, float sm, float sy, float much, float[] lead) {
        int from = h == 0 ? Clip.RIGHT : Clip.LEFT;
        float all = 0, x = 0, y = 0, z = 0, px = 0, py = 0, pz = 0, flat = 0, close = 0;
        // what a palm looks at there, and where its fingers point
        Vector3f palm = new Vector3f(), along = new Vector3f();
        // my right hand is at -x, and touches the left side of somebody who's facing me, which is their +x
        float mine = h == 0 ? -1 : 1, theirs = -mine;
        for (int i = 0; i < Clip.HOLDS.length; i++) {
            float w = c.at(role, from + i, t);
            if (w <= 0) {
                continue;
            }
            boolean own = false;
            Vector3f p, pole = new Vector3f(mine * 0.7f, -1, -0.35f), in = null, to = null;
            Matrix4f on = you.chest;
            switch (Clip.HOLDS[i]) {
                case "cheek" -> {
                    p = you.real ? you.point(you.head, theirs * 3.4f, 0.9f, -0.5f) : you.point(you.head, theirs * 4.5f, 1.6f, 1.4f);
                    in = new Vector3f(-theirs, 0, -0.35f);
                    to = new Vector3f(0, 0.7f, -0.75f);
                    on = you.head;
                }
                case "ear" -> {
                    // a strand of hair, and where it goes
                    p = you.real ? you.point(you.head, theirs * 3.55f, 2.9f, -1.3f) : you.point(you.head, theirs * 4.6f, 3.2f, 0);
                    in = new Vector3f(-theirs, -0.1f, 0.1f);
                    to = new Vector3f(0, 0.5f, -0.9f);
                    on = you.head;
                }
                case "hair" -> {
                    p = you.real ? you.point(you.head, theirs * 2.4f, 1.0f, -4.6f) : you.point(you.head, theirs * 3.6f, 1.4f, -4.9f);
                    in = new Vector3f(-theirs * 0.45f, 0, 0.9f);
                    to = new Vector3f(-theirs * 0.85f, 0.35f, -0.3f);
                    on = you.head;
                }
                case "waist" -> {
                    p = you.real ? you.point(you.chest, theirs * 3.3f, -0.8f, 0.2f) : you.point(you.chest, theirs * 4.6f, -1.4f, 0.4f);
                    pole.set(mine, -0.5f, -0.5f);
                    in = new Vector3f(-theirs, 0, 0);
                    to = new Vector3f(0, 0.15f, -1);
                }
                case "back" -> {
                    p = you.point(you.chest, theirs * 1.4f, 0.8f, -2.9f);
                    pole.set(mine, -0.35f, 0);
                    in = new Vector3f(0, 0, 1);
                    to = new Vector3f(-theirs, 0.35f, 0);
                }
                case "round" -> {
                    // all the way: one hand high up on their back, and the other low down
                    p = you.point(you.chest, theirs * -0.5f, h == 0 ? 3.0f : 0.4f, you.real ? -2.05f : -2.6f);
                    pole.set(mine, -0.25f, -0.2f);
                    in = new Vector3f(0, 0, 1);
                    to = new Vector3f(-theirs, 0.3f, 0);
                }
                case "shoulder" -> {
                    p = you.real ? you.point(you.chest, theirs * 3.5f, 5.3f, 0.2f) : you.point(you.chest, theirs * 5.0f, 6.4f, 0.3f);
                    pole.set(mine, -0.8f, 0);
                    in = new Vector3f(-theirs * 0.3f, -1, 0);
                    to = new Vector3f(theirs * 0.1f, 0.1f, -1);
                }
                case "chest" -> {
                    p = you.point(you.chest, theirs * 1.6f, 3.6f, 2.7f);
                    in = new Vector3f(0, 0, -1);
                    to = new Vector3f(-theirs * 0.35f, 1, 0);
                }
                case "collar" -> {
                    p = you.point(you.chest, theirs * 1.5f, 5.0f, you.real ? 2.0f : 2.7f);
                    in = new Vector3f(0, 0, -1);
                    to = new Vector3f(-theirs * 0.35f, 1, 0);
                }
                case "low" -> {
                    own = true;
                    // palm to palm, and each finger goes in between two of theirs
                    boolean dine = c.at(role, Clip.TABLE, t) > 0.5f;
                    p = you.real ? new Vector3f(mine * (dine ? 4.0f : 4.7f) + 0.14f, dine ? 19.4f : 21.8f, -0.25f).div(sm) : new Vector3f(mine * 6.2f, 13.2f, 0);
                    pole.set(mine * 0.35f, -1, -0.15f);
                    in = new Vector3f(0, -0.12f, 1);
                    to = new Vector3f(-mine * 0.12f, 1, 0.16f);
                }
                case "lips" -> {
                    // the back of it, for somebody to kiss
                    Vector3f m = you.real ? Flesh.mouth(you.who, 1) : new Vector3f(0, 1.5f, 4.4f);
                    p = you.head.transformPosition(new Vector3f(0, m.y - 0.25f, m.z + 0.35f));
                    in = new Vector3f(0, -0.35f, 1);
                    to = new Vector3f(theirs * 0.55f, -0.8f, -0.45f);
                    on = you.head;
                    pole.set(mine * 0.5f, -1, 0);
                }
                case "under" -> {
                    own = true;
                    Vector3f m = me.real ? Flesh.mouth(me.who, 1) : new Vector3f(0, 1.5f, 4.4f);
                    p = me.head.transformPosition(new Vector3f(mine * 0.9f, m.y - 1.7f, m.z + 1.6f));
                    in = new Vector3f(0, 0.8f, -0.6f);
                    to = new Vector3f(-mine, 0.1f, 0.35f);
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
                    p = me.real ? me.point(me.chest, 0.3f, 4.9f, 2.15f) : me.point(me.chest, 1.6f, 3.2f, 2.8f);
                    in = new Vector3f(0, -0.15f, -1);
                    to = new Vector3f(-mine, 0.55f, 0);
                }
                default -> {
                    own = true;
                    p = me.point(me.upper[h == 0 ? 2 : 3], 0, -5, me.real ? 2.1f : 2.6f);
                }
            }
            if (!own) {
                p.set(-p.x * sy / sm, p.y * sy / sm, -p.z * sy / sm);
            }
            if (in != null && you.real && me.real && (on == you.chest) && switch (Clip.HOLDS[i]) { case "back", "round", "shoulder" -> true; default -> false; }) {
                // as far round them as an arm can go, and no further
                float lo = 0, hi = 1, f = 0;
                for (int n = 0; n < 8; n++) {
                    Vector3f[] o = round(Clip.HOLDS[i], f, theirs, h);
                    Vector3f q = you.point(you.chest, o[0].x, o[0].y, o[0].z), g = on.transformDirection(new Vector3f(o[2]));
                    p = new Vector3f(-q.x * sy / sm, q.y * sy / sm, -q.z * sy / sm);
                    in = o[1];
                    to = o[2];
                    boolean far = me.beyond(h, p, new Vector3f(-g.x, g.y, -g.z)) > 0;
                    if (n == 0 && !far) {
                        break;
                    }
                    if (n > 0) {
                        if (far) {
                            lo = f;
                        } else {
                            hi = f;
                        }
                    }
                    f = n == 6 ? hi : (lo + hi) / 2;
                }
            }
            if (in != null && own && you.real && me.real) {
                palm.add(in.mul(w));
                along.add(to.mul(w));
                flat += w;
            } else if (in != null && you.real && me.real) {
                // everything of theirs that looks left is on my right
                on.transformDirection(in).normalize();
                on.transformDirection(to).normalize();
                palm.add(-in.x * w, in.y * w, -in.z * w);
                along.add(-to.x * w, to.y * w, -to.z * w);
                flat += w;
            }
            close += GRIPS[i] * w;
            all += w;
            x += p.x * w;
            y += p.y * w;
            z += p.z * w;
            px += pole.x * w;
            py += pole.y * w;
            pz += pole.z * w;
        }
        float there = lead == null ? 0 : Mth.clamp(lead[Lead.THERE + h * Lead.HAND], 0, 1);
        if (there > 0.001f) {
            // it's yours to put where you like
            // on the skin of a cheek, and with its fingers in what's hair
            Vector3f n = Lead.out(lead, h), g = Lead.along(lead, h), p = you.head.transformPosition(Lead.hand(lead, h).add(new Vector3f(n).mul(Mth.lerp(Mth.clamp(lead[Lead.ROUND + h * Lead.HAND] * 2 - 0.4f, 0, 1), 0.5f, 0.35f))));
            you.head.transformDirection(n).normalize();
            you.head.transformDirection(g).normalize();
            p.set(-p.x * sy / sm, p.y * sy / sm, -p.z * sy / sm);
            there = there * there * (3 - 2 * there);
            float w = all > 0.001f ? 1 - there : 0, k = all > 0.001f ? all : 1;
            palm.mul(w / k).add(n.x * (1 - w), -n.y * (1 - w), n.z * (1 - w));
            along.mul(w / k).add(-g.x * (1 - w), g.y * (1 - w), -g.z * (1 - w));
            flat = flat * w + (1 - w);
            x = (x / k * w + p.x * (1 - w)) * k;
            y = (y / k * w + p.y * (1 - w)) * k;
            z = (z / k * w + p.z * (1 - w)) * k;
            px = px * w + mine * 0.75f * (1 - w);
            py = py * w - (1 - w);
            pz = pz * w - 0.2f * (1 - w);
            all = all > 0.001f ? all : there;
            if (all == there) {
                x *= there;
                y *= there;
                z *= there;
            }
        }
        if (all > 0.001f && there < 0.5f) {
            // fingers close round whatever it is that they've got hold of
            q_.v[h == 0 ? Pose.RGRIP : Pose.LGRIP] += close * Math.min(1, much);
        }
        if (all > 0.001f) {
            Vector3f to = new Vector3f(x / all, y / all, z / all), pole = new Vector3f(px, py, pz).normalize();
            float k = Math.min(1, all) * much;
            if (flat > 0.3f && palm.lengthSquared() > 1.0E-4f && along.lengthSquared() > 1.0E-4f) {
                me.lay(h, to, palm.normalize(), along, pole, k);
            } else {
                me.reach(h, to, pole, k);
            }
        }
    }
}
