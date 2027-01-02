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
    /** Which way the two of them are going as they rock, for hair and skirts that come after: from the first one's left. */
    public float swish;
    /** What time it is for the two of them, if that isn't how far into it they are. */
    public float clock = -1;
    /** Only to see where they'll be in a moment: nothing of it is remembered. */
    boolean peek;
    /** How far to that side hands have gone that hold each other. */
    private float drift;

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
            // whoever's lips have parted is a little lower, and a little nearer, so that they close over the other's
            float soft = this.stir * Mth.clamp((Math.min(pa.v[Pose.PUCKER], pb.v[Pose.PUCKER]) - 0.5f) * 2, 0, 1), wa = Live.parts(t, true) * soft, wb = Live.parts(t, false) * soft;
            float gap = Math.max(c.at(0, Clip.GAP, t), c.at(1, Clip.GAP, t)) / 2;
            Pose ka = new Pose().set(pa), kb = new Pose().set(pb);
            Solid x = a.real && b.real ? new Solid(a, sa, false) : null, y = x == null ? null : new Solid(b, sb, true);
            float back = 0;
            for (int n = 0; ; n++) {
                meet(meet, gap, wa, wb);
                if (n == 6 || x == null || !x.there() || !y.there()) {
                    break;
                }
                // noses go past each other, and foreheads don't bump: you tip your head back for that, as far as it takes and no further
                x.again();
                y.again();
                float deep = Math.max(x.head(y, true, Solid.HEAD, null), y.head(x, true, Solid.HEAD, null)) - 0.05f;
                if (Math.abs(deep) < 0.02f || deep < 0 && back <= 0) {
                    break;
                }
                back = Mth.clamp(back + deep * 20, 0, 20);
                pa.set(ka);
                pb.set(kb);
                pa.v[Pose.HB] -= back * meet;
                pb.v[Pose.HB] -= back * meet;
                a.solve(pa);
                b.solve(pb);
            }
        }
        if (this.lead == null && meet < 0.99f && a.real && b.real) {
            apart(1 - meet);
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
        if (a.real && b.real && Math.abs(Mth.sin(rad(pa.v[Pose.YAW]))) > 0.7f) {
            shoulders();
        }
        this.swish = this.drift = 0;
        float sway = this.lead != null ? this.lead[Lead.SWAY] : Math.max(c.at(0, Clip.SWAY, t), c.at(1, Clip.SWAY, t)) * much;
        if (sway > 0.002f) {
            rock(sway, this.lead != null ? 2.1f * this.lead[Lead.SINK] : 0, this.lead != null ? this.lead[Lead.BEAT] : t * Mth.TWO_PI * (c.loop ? Math.max(1, Math.round(c.ticks / BEAT)) / (float) c.ticks : 1 / BEAT));
        }
        Grasp[] g = new Grasp[4];
        for (int h = 0; h < 2; h++) {
            g[h] = hand(c, 0, t, h, a, b, pa, sa, sb, much, this.lead != null && this.leads ? this.lead : null, this.lead != null && !this.leads ? this.lead : null, this.drift);
            g[h + 2] = hand(c, 1, t, h, b, a, pb, sb, sa, much, this.lead != null && !this.leads ? this.lead : null, this.lead != null && this.leads ? this.lead : null, -this.drift);
        }
        for (int h = 0; h < 2; h++) {
            a.turned[h] = b.turned[h] = Float.NaN;
            a.gone[h] = b.gone[h] = null;
        }
        if (a.real && b.real) {
            for (int i = 0; i < 4; i++) {
                Doll d = i < 2 ? a : b;
                if (g[i] != null && !g[i].weave && d.aside[g[i].h] != null) {
                    g[i].to.add(new Vector3f(d.aside[g[i].h]).mul(d.keeps(this.clock >= 0 ? this.clock : t)));
                }
            }
            touch(g);
            float now = this.clock >= 0 ? this.clock : t;
            if (this.peek) {
                return;
            }
            a.steady(pa, now, 0);
            b.steady(pb, now, 0);
            Solid x = new Solid(a, sa, false), y = new Solid(b, sb, true);
            for (int n = 0; n < 6 && x.there() && y.there(); n++) {
                for (int i = 0; i < 4; i++) {
                    if (g[i] == null || !g[i].weave && !g[i].own) {
                        out(i < 2 ? a : b, i % 2, i < 2 ? pa : pb, i < 2 ? x : y, i < 2 ? y : x);
                    }
                }
            }
            a.follow(pa, now, new boolean[] { g[0] != null && g[0].weave, g[1] != null && g[1].weave });
            b.follow(pb, now, new boolean[] { g[2] != null && g[2].weave, g[3] != null && g[3].weave });
        }
    }

    /** Arms go on from where these two's were. */
    void recall(Pair o) {
        a.recall(o.a);
        b.recall(o.b);
    }

    /** What a hand is on its way to. */
    private static final class Grasp {
        int h;
        Doll me;
        Pose q;
        boolean flat, own, weave;
        Vector3f from, to, palm, along, pole;
        /** How much of it has happened, and how far the fingers may close. */
        float k, close;
    }

    /** Skin stops at skin. Hands rest on what they touch, arms go round each other, and fingers close until there's something between them. */
    private void touch(Grasp[] g) {
        Solid x = new Solid(a, sa, false), y = new Solid(b, sb, true);
        if (!x.there() || !y.there()) {
            return;
        }
        for (int n = 0; n < 3; n++) {
            for (int i = 0; i < 4; i++) {
                if (g[i] != null) {
                    rest(g[i], i < 2 ? x : y, i < 2 ? y : x, n);
                }
            }
        }
        for (Grasp o : g) {
            if (o != null && !o.weave) {
                Vector3f by = new Vector3f(o.to).sub(o.from);
                o.me.gone[o.h] = by.mul(Math.min(1, 1.6f / Math.max(1.6f, by.length())));
            }
        }
        for (int i = 0; i < 2; i++) {
            // my right hand, and the left one of whoever's in front of me
            if (g[i] != null && g[3 - i] != null && g[i].weave && g[3 - i].weave && g[i].flat && g[3 - i].flat) {
                weave(g[i], g[3 - i], x, y);
            }
        }
        for (int i = 0; i < 4; i++) {
            if (g[i] != null && g[i].flat && !g[i].weave) {
                close(g[i], i < 2 ? x : y, i < 2 ? y : x);
            }
        }
    }

    /** How thick what they're wearing is. */
    private static final float WOOL = 0.16f, SOFT = 0.05f;
    private static final int TURNS = 9;
    private static final float WRUNG = 1.6E-5f;
    private static final float HOLD = 1.6E-5f;

    /** Put a hand down, with the elbow out of everybody's way, and the palm on top of whatever's under it. */
    private static void rest(Grasp g, Solid me, Solid you, int n) {
        Doll d = g.me;
        int h = g.h;
        // the elbow goes where there's room for it
        Vector3f s = d.shoulder(h), way = new Vector3f(g.to);
        if (g.flat) {
            way.sub(new Vector3f(g.along).normalize().mul(1.3f));
        }
        way.sub(s);
        d.chest.invertAffine(new Matrix4f()).transformDirection(way).normalize();
        float[] cost = new float[TURNS];
        float least = 1.0E9f;
        for (int i = 0; i < TURNS; i++) {
            float a = (i - TURNS / 2) * 26;
            put(g, new Vector3f(g.pole).rotateAxis(a * Mth.DEG_TO_RAD, way.x, way.y, way.z));
            me.arm(h);
            cost[i] = bump(g, me, you) + a * a * 1.2E-6f + (Float.isNaN(d.turn[h]) ? 0 : (a - d.turn[h]) * (a - d.turn[h]) * HOLD);
            // and no further round than a shoulder goes
            float wrung = Math.max(0, Math.abs(d.wrung(h)) - 62);
            cost[i] += wrung * wrung * WRUNG;
            least = Math.min(least, cost[i]);
        }
        float all = 0, turn = 0;
        for (int i = 0; i < TURNS; i++) {
            float w = (float) Math.exp(-(cost[i] - least) / 0.012f);
            all += w;
            turn += w * (i - TURNS / 2) * 26;
        }
        Vector3f pole = new Vector3f(g.pole).rotateAxis(turn / all * Mth.DEG_TO_RAD, way.x, way.y, way.z);
        d.turned[h] = turn / all;
        put(g, pole);
        me.arm(h);
        if (g.weave) {
            return;
        }
        // what's still in the way pushes the whole arm aside, and the hand goes along
        for (int i = 0; i < 4 && !g.own; i++) {
            Vector3f push = push(g, me, you);
            if (push.lengthSquared() < 4.0E-4f) {
                break;
            }
            g.to.add(me.shareWay(push).div(me.size));
            put(g, pole);
            me.arm(h);
        }
        if (!g.flat) {
            return;
        }
        // as near as it goes
        for (int i = 0; i < 3; i++) {
            float gap = Mth.clamp(palm(g, me, g.own ? me : you), -1.2f, 0.9f);
            g.to.add(new Vector3f(g.palm).normalize().mul(gap / me.size * (gap < 0 ? 1 / Math.max(0.3f, g.k) : g.k)));
            put(g, pole);
            me.arm(h);
        }
    }

    private static void put(Grasp g, Vector3f pole) {
        g.me.again(g.h);
        if (g.flat) {
            g.me.lay(g.h, g.to, new Vector3f(g.palm).normalize(), g.along, pole, g.k);
        } else {
            g.me.reach(g.h, g.to, pole, g.k);
        }
    }

    /** How much an arm goes through somebody, whoever it is. */
    private static float bump(Grasp g, Solid me, Solid you) {
        Doll d = g.me;
        float all = 0, fat = d.slim ? 0.86f : 1;
        for (int i = 0; i < 6; i++) {
            // from halfway down the upper arm to the wrist
            Vector3f p = me.share(i < 2 ? d.point(d.upper[g.h], 0, i == 0 ? -2.4f : -3.6f, 0) : d.point(d.lower[g.h], 0, (2 - i) * 1.15f, 0));
            float r = (i < 2 ? 0.66f : 0.62f - 0.07f * (i - 2)) * fat * me.size, in = r + WOOL - you.far(p.x, p.y, p.z, Solid.BODY | Solid.HEAD | Solid.ARMS | Solid.FORE);
            if (in > 0) {
                all += in * in;
            }
            if (i > 0) {
                in = r - 0.15f - me.far(p.x, p.y, p.z, Solid.BODY | Solid.HEAD | (g.h == 0 ? 16 | 64 : 8 | 32));
                if (in > 0) {
                    all += in * in;
                }
            }
        }
        return all;
    }

    /** Which way out of them an arm would have to go, and how far. */
    private static Vector3f push(Grasp g, Solid me, Solid you) {
        Doll d = g.me;
        float fat = d.slim ? 0.86f : 1, most = 0;
        Vector3f o = new Vector3f();
        for (int i = 1; i < 6; i++) {
            Vector3f p = me.share(i < 2 ? d.point(d.upper[g.h], 0, -3.6f, 0) : d.point(d.lower[g.h], 0, (2 - i) * 1.15f, 0));
            float in = (i < 2 ? 0.66f : 0.62f - 0.07f * (i - 2)) * fat * me.size + WOOL - you.far(p.x, p.y, p.z, Solid.BODY | Solid.HEAD | Solid.ARMS | Solid.FORE);
            // two arms each give way to the other
            in *= you.part > 2 ? 0.7f : 1;
            if (in > most) {
                // the nearer to the shoulder, the further the hand has to go for it
                most = in;
                o.set(you.nx, you.ny, you.nz).mul(Math.min(0.8f, in * Mth.lerp(i / 5f, 2.1f, 1)));
            }
        }
        return o.mul(Math.min(1, g.k * 1.5f));
    }

    /** Wherever an arm is on its way to, it doesn't go through anybody to get there. */
    private static void out(Doll d, int h, Pose q, Solid me, Solid you) {
        float fat = d.slim ? 0.86f : 1, all = 0, most = 0;
        Vector3f o = new Vector3f();
        float[][] r = me.rods(h, d.fingers(h, q.v));
        for (int i = 1; i < 6 + 2 * r.length; i++) {
            float x, y, z, thick, far = 1;
            if (i < 6) {
                Vector3f p = me.share(i < 2 ? d.point(d.upper[h], 0, -3.6f, 0) : d.point(d.lower[h], 0, (2 - i) * 1.15f, 0));
                x = p.x;
                y = p.y;
                z = p.z;
                thick = (i < 2 ? 0.66f : 0.62f - 0.07f * (i - 2)) * fat * me.size + 0.5f * WOOL;
                far = Mth.lerp(i / 5f, 2.1f, 1);
            } else {
                float[] e = r[(i - 6) / 2];
                float t = i < 14 ? 0.25f + 0.6f * (i % 2) : i % 2;
                x = Mth.lerp(t, e[0], e[3]);
                y = Mth.lerp(t, e[1], e[4]);
                z = Mth.lerp(t, e[2], e[5]);
                thick = e[6];
            }
            float in = thick - 0.05f - you.far(x, y, z, Solid.BODY | Solid.HEAD | Solid.ARMS | Solid.FORE);
            if (in > 0) {
                in *= you.part > 2 ? 0.6f : 1;
                most = Math.max(most, in);
                float w = in * in;
                o.add(you.nx * in * far * w, you.ny * in * far * w, you.nz * in * far * w);
                all += w;
            }
        }
        if (most > 0.001f) {
            o.div(all);
            d.nudge(h, me.shareWay(o.mul(1.2f / Math.max(1.2f, o.length()))).div(me.size));
            me.arm(h);
        }
    }

    private static final int TOUCHED = Solid.BODY | Solid.HEAD | Solid.ARMS | Solid.LEGS;

    private static float wool(int part) {
        return part == 2 ? 0 : WOOL;
    }

    /** How much room there is between a palm and somebody's skin, or what they wear over it. */
    private static float palm(Grasp g, Solid me, Solid on) {
        Hand k = Hand.of(g.me.who);
        float[][] r = me.rods(g.h, g.me.fingers(g.h, g.q.v));
        float gap = 9;
        for (int f = 0; f < 4; f++) {
            for (int i = 0; i < 3; i++) {
                float t = 0.15f + 0.4f * i, d = on.far(Mth.lerp(t, r[f][0], r[f][3]), Mth.lerp(t, r[f][1], r[f][4]), Mth.lerp(t, r[f][2], r[f][5]), g.own ? TOUCHED & ~(Solid.ARMS) : TOUCHED);
                gap = Math.min(gap, d - r[f][6] - wool(on.part));
            }
        }
        return gap > 8 ? 0 : gap + SOFT;
    }

    /** Close every finger until it's on something. */
    private static void close(Grasp g, Solid me, Solid you) {
        Solid on = g.own ? me : you;
        Hand k = Hand.of(g.me.who);
        float[][] is = g.me.fingers(g.h, g.q.v), to = new float[Hand.FINGERS][];
        for (int f = 0; f < Hand.FINGERS; f++) {
            // nobody holds their fingers quite flat, or their thumb right out
            float most = f == Hand.THUMB ? 0.6f : g.close, u = f == Hand.THUMB ? -0.45f : -0.8f, was = room(k, g, me, on, f, u);
            if (was > 0) {
                for (float v = u + 0.14f; ; v += 0.14f) {
                    v = Math.min(v, most);
                    float now = room(k, g, me, on, f, v);
                    if (now <= 0) {
                        // somewhere between the last time and this time
                        u += (v - u) * was / (was - now);
                        break;
                    }
                    u = v;
                    was = now;
                    if (v >= most) {
                        break;
                    }
                }
            }
            to[f] = finger(k, f, u);
        }
        g.me.fingers[g.h] = Hand.mix(is, to, g.k);
    }

    /** Palm to palm, with each of their fingers between two of mine: everybody's first, in turn, from the side where the thumbs are. */
    private static void weave(Grasp p, Grasp o, Solid me, Solid you) {
        Grasp[] g = { p, o };
        Solid[] w = { me, you };
        float k = Math.min(p.k, o.k);
        Vector3f[] to = new Vector3f[2], palm = new Vector3f[2], up = new Vector3f[2];
        Hand[] hand = new Hand[2];
        for (int i = 0; i < 2; i++) {
            to[i] = w[i].share(new Vector3f(g[i].to));
            palm[i] = w[i].shareWay(new Vector3f(g[i].palm)).normalize();
            up[i] = w[i].shareWay(new Vector3f(g[i].along)).normalize();
            hand[i] = Hand.of(g[i].me.who);
        }
        Vector3f at = new Vector3f(to[0]).add(to[1]).mul(0.5f), in = new Vector3f(palm[0]).sub(palm[1]).normalize(), along = new Vector3f(up[0]).add(up[1]);
        along.sub(new Vector3f(in).mul(along.dot(in))).normalize();
        // towards the thumbs: for a right hand it's on the left of somebody who looks along their own palm, with their fingers up
        Vector3f side = new Vector3f(along).cross(in).mul((p.h == 0) != me.turned ? 1 : 1);
        if (p.h == 1) {
            side.negate();
        }
        // where each of eight fingers goes through
        float[] natural = new float[8], through = new float[8], thick = new float[8];
        for (int f = 0; f < 4; f++) {
            for (int i = 0; i < 2; i++) {
                Vector3f a = hand[i].joint[f][0], b = hand[i].joint[f][1];
                natural[f * 2 + i] = Mth.lerp(0.85f, a.z, b.z) * w[i].size;
                thick[f * 2 + i] = hand[i].thick[f][0] * w[i].size;
            }
        }
        float mean = 0, was = 0;
        for (int j = 0; j < 8; j++) {
            through[j] = j == 0 ? 0 : through[j - 1] - (thick[j - 1] + thick[j]) * 0.90f;
            mean += through[j] / 8;
            was += natural[j] / 8;
        }
        float[] shift = new float[2];
        for (int j = 0; j < 8; j++) {
            through[j] += was - mean;
            shift[j & 1] += (through[j] - natural[j]) / 4;
        }
        for (int i = 0; i < 2; i++) {
            Hand n = hand[i];
            float z = w[i].size, high = 0;
            for (int f = 0; f < 4; f++) {
                high -= (n.joint[f][0].y + 4.2f) * z / 4;
            }
            // the webs between the fingers meet, and from there the palms lean away from each other a little, down to the wrists
            Vector3f mine = new Vector3f(in).mul(i == 0 ? 1 : -1), way = new Vector3f(along).add(new Vector3f(mine).mul(LEAN)).normalize(), look = new Vector3f(mine).sub(new Vector3f(along).mul(LEAN)).normalize();
            Vector3f to_ = new Vector3f(at).add(new Vector3f(along).mul(WEB)).add(new Vector3f(side).mul(shift[i])).sub(new Vector3f(way).mul(high - 1.3f * z)).sub(new Vector3f(look).mul((n.mid + n.half + 0.02f) * z));
            way.rotateAxis((i == 0 ? 1 : -1) * ROUND * (p.h == 0 ? 1 : -1), in.x, in.y, in.z);
            Grasp q = g[i];
            q.to.lerp(w[i].own(to_), k);
            q.palm.lerp(w[i].shareWay(look), k).normalize();
            q.along.set(new Vector3f(q.along).normalize().lerp(w[i].shareWay(way), k));
            put(q, q.pole);
            w[i].arm(q.h);
        }
        float[][][] s = new float[2][Hand.FINGERS][4];
        for (int i = 0; i < 2; i++) {
            for (int f = 0; f < 4; f++) {
                Vector3f a = hand[i].joint[f][0], b = hand[i].joint[f][1];
                float by = through[f * 2 + i] - natural[f * 2 + i] - shift[i];
                s[i][f][3] = (float) Math.atan2(by, a.distance(b) * 0.85f * w[i].size);
            }
            s[i][Hand.THUMB] = new float[] { i == 0 ? TA : TB, 0, 0, i == 0 ? TS : TT };
        }
        for (int i = 0; i < 2; i++) {
            // and round, until they're on the back of the other hand
            float[][] r = w[1 - i].rods(g[1 - i].h, s[1 - i]);
            for (int f = 0; f < 5; f++) {
                float u = 0, last = 1;
                for (float v = 0; v <= 1.01f; v += 0.1f) {
                    float[] c = lock(f, v);
                    c[3] = s[i][f][3];
                    if (f == Hand.THUMB) {
                        c[0] += s[i][f][0];
                    }
                    Vector3f[] j = hand[i].joints(f, c);
                    for (int e = 0; e < 4; e++) {
                        j[e] = w[i].share(Hand.put(g[i].me, g[i].h, j[e]));
                    }
                    float gap = 9;
                    for (int e = f == Hand.THUMB ? 0 : 1; e < 3; e++) {
                        float[] rod = { j[e].x, j[e].y, j[e].z, j[e + 1].x, j[e + 1].y, j[e + 1].z, hand[i].thick[f][e] * w[i].size };
                        for (int m = 0; m < 4; m++) {
                            gap = Math.min(gap, Solid.between(rod, r[m]));
                        }
                        if (f == Hand.THUMB) {
                            gap = Math.min(gap, Math.min(Solid.between(rod, r[16]), Solid.between(rod, r[17])));
                        }
                    }
                    gap += 0.05f;
                    if (gap <= 0) {
                        u = v == 0 ? 0 : v - 0.1f + 0.1f * last / (last - gap);
                        break;
                    }
                    last = gap;
                    u = v;
                }
                float[] c = lock(f, u);
                c[3] = s[i][f][3];
                if (f == Hand.THUMB) {
                    c[0] += s[i][f][0];
                }
                s[i][f] = c;
            }
            g[i].me.fingers[g[i].h] = Hand.mix(g[i].me.fingers(g[i].h, g[i].q.v), s[i], k);
        }
    }

    static float WEB = 0.1f, LEAN = 0.2f, ROUND = 0.06f, TA = -0.35f, TB = -0.35f, TS = 0.20f, TT = -0.16f;

    private static float[] lock(int f, float u) {
        return f == Hand.THUMB ? new float[] { 0.5f * u, 0.8f * u, 0.7f * u, 0 } : new float[] { 0.10f + 0.25f * u, 1.25f * u, 0.85f * u, 0 };
    }

    private static float[] finger(Hand k, int f, float u) {
        if (f == Hand.THUMB) {
            return u < 0 ? new float[] { 1.1f * u, 0.15f * u, 0.1f * u, 0 } : new float[] { 0.55f * u, 0.35f * u, 0.25f * u, 0 };
        }
        float[] c = Hand.curl(u);
        c[3] = k.calm[f];
        return c;
    }

    /** How far a finger that's bent this much is from whatever it's closing on. */
    private static float room(Hand k, Grasp g, Solid me, Solid on, int f, float u) {
        Vector3f[] j = k.joints(f, finger(k, f, u));
        float gap = 9;
        for (int i = 1; i < 4; i++) {
            j[i] = me.share(Hand.put(g.me, g.h, j[i]));
            float r = k.thick[f][Math.min(2, i - 1)] * me.size * (i == 3 ? 0.85f : 0.95f);
            gap = Math.min(gap, on.far(j[i].x, j[i].y, j[i].z, g.own ? TOUCHED & ~Solid.ARMS : TOUCHED) - r - wool(on.part));
            if (i > 1) {
                gap = Math.min(gap, on.far((j[i].x + j[i - 1].x) / 2, (j[i].y + j[i - 1].y) / 2, (j[i].z + j[i - 1].z) / 2, g.own ? TOUCHED & ~Solid.ARMS : TOUCHED) - r - wool(on.part));
            }
        }
        return gap + SOFT;
    }

    /** Mouth on mouth, or as near as they're meant to be. */
    private void meet(float meet, float gap, float wa, float wb) {
        float ca = 0, cb = 0, ta = 0, tb = 0;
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

    /** Two heads can't be in the same place: whoever's too near goes a little to the side, and so does the other one. */
    private void apart(float k) {
        Solid x = new Solid(a, sa, false), y = new Solid(b, sb, true);
        if (!x.there() || !y.there()) {
            return;
        }
        float[] n = new float[3], m = new float[3];
        for (int i = 0; i < 5; i++) {
            float p = x.head(y, false, Solid.HEAD | Solid.BODY, n), o = y.head(x, false, Solid.HEAD | Solid.BODY, m);
            if (Math.max(p, o) < 0.01f) {
                return;
            }
            // out of the other one, along the ground
            float dx = p > o ? n[0] : -m[0], dz = p > o ? n[2] : -m[2], l = (float) Math.sqrt(dx * dx + dz * dz), far = Math.max(p, o) * 0.55f * k / Math.max(0.5f, l);
            if (Math.abs(Mth.sin(rad(pa.v[Pose.YAW]))) > 0.7f) {
                // side by side there's only one way to go
                dx = 0;
                dz = -1;
                far = Math.max(p, o) * 0.55f * k;
            }
            pa.v[Pose.X] -= dx * far / sa;
            pa.v[Pose.Z] += dz * far / sa;
            pb.v[Pose.X] -= dx * far / sb;
            pb.v[Pose.Z] += dz * far / sb;
            a.solve(pa);
            b.solve(pb);
            x.again();
            y.again();
        }
    }

    /** How many ticks it takes to go from one foot to the other and back. */
    static final float BEAT = 88;

    /**
     * From one foot to the other and back, slowly, as people do who are holding each other, whether there's music or not. The hips go
     * first, then the ribs, and the head comes last; the foot that has nothing to carry comes up at the heel. Both do it as one: what was
     * touching goes on touching, and no foot slides on the ground.
     */
    private void rock(float k, float sink, float beat) {
        Doll[] d = { a, b };
        Pose[] q = { pa, pb };
        float[] size = { sa, sb }, high = new float[2];
        Vector3f[][] foot = new Vector3f[2][2];
        for (int i = 0; i < 2; i++) {
            high[i] = d[i].root.m31();
            for (int h = 0; h < 2; h++) {
                foot[i][h] = d[i].ankle(h);
            }
        }
        Vector3f was = between();
        float hip = Mth.sin(beat), late = Mth.sin(beat - 0.42f), last = Mth.sin(beat - 0.75f), over = 1.9f * hip * k, top = 1.75f * late * k, turn = 4.5f * Mth.sin(beat - 0.3f) * k;
        for (int i = 0; i < 2; i++) {
            float[] v = q[i].v;
            // everything of the other one's is the other way round
            float side = i == 0 ? 1 : -1, r = 4.4f * hip * k * side, x = -v[Pose.X], z = v[Pose.Z], s = Mth.sin(rad(turn)), c = Mth.cos(rad(turn));
            v[Pose.X] = -(x * c + z * s) - over * side / size[i];
            v[Pose.Z] = z * c - x * s;
            v[Pose.YAW] -= turn;
            v[Pose.ROLL] += r;
            float ts = (-(top - over) * side / size[i] * Mth.RAD_TO_DEG - 13 * r) / 11;
            v[Pose.TS] += ts;
            v[Pose.HS] += -(r + ts) - 1.6f * last * k * side;
            v[Pose.TT] += 2.2f * Mth.cos(beat - 0.3f) * k * side;
        }
        for (int n = 0; n < 3; n++) {
            for (int i = 0; i < 2; i++) {
                d[i].solve(q[i]);
                // going over the middle both knees give a little
                float up = high[i] - sink / size[i] - 0.38f * k * (1 - hip * hip);
                Vector3f[] to = new Vector3f[2];
                for (int h = 0; h < 2; h++) {
                    float weight = 0.5f + 0.5f * hip * (h == 0 ? -1 : 1) * (i == 0 ? 1 : -1), free = Mth.clamp((0.42f - weight) / 0.42f, 0, 1);
                    free = free * free * (3 - 2 * free) * k;
                    to[h] = new Vector3f(foot[i][h]).add(0, 0.95f * free, 0.35f * free);
                    up = Math.min(up, d[i].highest(h, to[h], Math.min(1, k * 3)));
                }
                d[i].root.m31(up);
                for (int h = 0; h < 2; h++) {
                    d[i].plant(q[i], h, to[h]);
                }
                d[i].stand(q[i], up);
                d[i].solve(q[i]);
            }
            if (n == 2) {
                break;
            }
            // and lips that were on each other still are
            Vector3f off = between().sub(was);
            for (int i = 0; i < 2; i++) {
                float side = i == 0 ? 1 : -1;
                // the one's right is the other one's left, and the same goes for what's in front
                q[i].v[Pose.X] += off.x / 2 / size[i];
                q[i].v[Pose.Z] -= off.z / 2 / size[i];
                high[i] -= side * off.y / 2 / size[i];
            }
        }
        this.drift = 1.6f * last * k;
        this.swish = Mth.cos(beat - 0.5f) * k;
    }

    /** From one mouth to the other: what they'd both have to do about it, each half. */
    private Vector3f between() {
        Vector3f x = mouth(a, pa, sa), y = mouth(b, pb, sb);
        return new Vector3f(x.x + y.x, x.y - y.y, x.z + y.z);
    }

    private static float rad(float d) {
        return d * Mth.DEG_TO_RAD;
    }

    /** Side by side there has to be room for two shoulders. */
    private void shoulders() {
        Solid x = new Solid(a, sa, false), y = new Solid(b, sb, true);
        if (!x.there() || !y.there()) {
            return;
        }
        for (int n = 0; n < 4; n++) {
            float in = Math.max(near(a, x, y), near(b, y, x));
            if (in < 0.001f) {
                return;
            }
            pa.v[Pose.Z] -= in * 0.55f / sa;
            pb.v[Pose.Z] -= in * 0.55f / sb;
            a.solve(pa);
            b.solve(pb);
            x.again();
            y.again();
        }
    }

    /** How deep an arm that only hangs there would be in whoever's next to it. */
    private static float near(Doll d, Solid me, Solid you) {
        float in = 0;
        for (int h = 0; h < 2; h++) {
            for (int i = 0; i < 5; i++) {
                Vector3f p = me.share(d.point(d.upper[h], 0, 0.2f - i * 1.1f, 0));
                // an arm that's behind theirs can stay where it is
                float deep = (0.78f - 0.02f * i) * (d.slim ? 0.86f : 1) * me.size + WOOL - you.far(p.x, p.y, p.z, Solid.BODY | Solid.ARMS), k = Mth.clamp(Math.abs(you.nz) * 1.6f - 0.4f, 0, 1);
                in = Math.max(in, deep * k);
            }
        }
        return in;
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
        // when they've stopped being careful, they come at you with all of themselves, and you go back a little under it
        float storm = Math.min(1, l[Lead.GRAB] + l[Lead.FACE] + l[Lead.GONE]);
        o.v[Pose.TB] += 4.5f * storm;
        q.v[Pose.TB] -= 3.5f * storm;
        for (Pose p : new Pose[] { o, q }) {
            p.v[Pose.BROW] += 0.7f * storm;
            p.v[Pose.FROWN] -= 0.8f * storm;
            p.v[Pose.BLUSH] = Math.min(1.25f, p.v[Pose.BLUSH] + 0.45f * storm);
        }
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
        crouch(q, down / mine);
        crouch(o, sink / theirs);
        a.solve(pa);
        b.solve(pb);
        if (l[Lead.BROWS] > 0.01f) {
            float k = l[Lead.BROWS];
            for (Pose p : new Pose[] { o, q }) {
                p.v[Pose.HB] = Mth.lerp(k, p.v[Pose.HB], 11);
                p.v[Pose.HT] *= 1 - k;
            }
            a.solve(pa);
            b.solve(pb);
            brows(k);
        }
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
    private static final float[] GRIPS = { 16, 34, 16, 38, 34, 8, 74, 10, 78, 20, 14, 30, -6, 16, 12, 40, 30, 60, 18 };

    /** And how wide a way round a hand takes to get there. */
    private static final float[] AROUND = { 1.2f, 2.4f, 3.0f, 1.6f, 2.0f, 0.4f, 0, 0, 0.5f, 0, 0, 0, 0, 3.2f, 0, 0, 1.2f, 0, 2.2f };

    /** From where a hand would like to be on somebody's back or shoulder, to where it goes if that's too far: the place, what the palm looks at, and where the fingers point. */
    private static Vector3f[] round(String hold, float f, float side, int h) {
        if (hold.equals("shoulder")) {
            return new Vector3f[] { new Vector3f(side * Mth.lerp(f, 3.5f, 3.7f), Mth.lerp(f, 5.45f, 4.7f), Mth.lerp(f, 0.2f, 1.5f)), new Vector3f(-side * 0.3f, Mth.lerp(f, -1, -0.3f), -0.8f * f), new Vector3f(side * 0.1f, Mth.lerp(f, 0.1f, 1), Mth.lerp(f, -1, -0.15f)) };
        }
        if (hold.equals("neck")) {
            // behind their neck; or if they're too tall for that, as far over the shoulder as it goes
            return new Vector3f[] { new Vector3f(side * Mth.lerp(f, 0.8f, 3.1f), Mth.lerp(f, 5.0f, 5.5f), Mth.lerp(f, -1.9f, 0.4f)), new Vector3f(-side * 0.15f * f, -Mth.lerp(f, 0.35f, 1), 1 - 0.9f * f), new Vector3f(-side * (1 - 0.7f * f), -0.55f * (1 - f), -0.5f - 0.5f * f) };
        }
        if (hold.equals("waist")) {
            // round the small of their back, with the thumb in front of it
            float a = Mth.lerp(f, 52, 96) * Mth.DEG_TO_RAD, s = Mth.sin(a), c = Mth.cos(a);
            return new Vector3f[] { new Vector3f(side * 3.25f * s, -1.1f, 0.15f - 2.6f * c), new Vector3f(-side * s, 0, c), new Vector3f(-side * c, 0.16f, -s) };
        }
        boolean back = hold.equals("back");
        if (!back && h == 1) {
            // over the shoulder, and down behind it
            return new Vector3f[] { new Vector3f(side * Mth.lerp(f, 0.9f, 2.6f), Mth.lerp(f, 4.2f, 5.1f), Mth.lerp(f, -2.1f, -0.6f)), new Vector3f(0, -f, 1 - 0.6f * f), new Vector3f(-side * 0.5f, Mth.lerp(f, -0.9f, -0.5f), -f) };
        }
        float a = Mth.lerp(f, back ? 25 : -9, 90) * Mth.DEG_TO_RAD, s = Mth.sin(a), c = Mth.cos(a), y = Mth.lerp(f, back ? 0.8f : h == 1 ? 3.6f : 0.2f, back ? -0.4f : h == 1 ? 2.6f : -0.6f);
        return new Vector3f[] { new Vector3f(side * 3.35f * s, y, 0.2f - (back ? 3.3f : 2.75f) * c), new Vector3f(-side * s, 0, c), new Vector3f(-side * c, Mth.lerp(f, 0.32f, 0.15f), -s) };
    }

    /** Whether the arm on that side of the other one is round somebody's waist as well. */
    private static boolean crossed(Clip c, int role, int h, float t) {
        int from = h == 0 ? Clip.LEFT : Clip.RIGHT;
        return c.at(1 - role, from + 1, t) + c.at(1 - role, from + 2, t) > 0.3f;
    }

    private static Grasp hand(Clip c, int role, float t, int h, Doll me, Doll you, Pose q_, float sm, float sy, float much, float[] lead, float[] led, float drift) {
        int from = h == 0 ? Clip.RIGHT : Clip.LEFT;
        float all = 0, x = 0, y = 0, z = 0, px = 0, py = 0, pz = 0, flat = 0, close = 0, mineToo = 0, weave = 0, wide = 0, high = 0;
        // what a palm looks at there, and where its fingers point
        Vector3f palm = new Vector3f(), along = new Vector3f();
        // my right hand is at -x, and touches the left side of somebody who's facing me, which is their +x
        float mine = h == 0 ? -1 : 1, theirs = -mine;
        for (int i = 0; i < Clip.HOLDS.length; i++) {
            float w = c.at(role, from + i, t);
            if (led != null && led[Lead.GRAB] + led[Lead.FACE] + led[Lead.GONE] > 0.001f) {
                // first your collar, and then one hand in your hair, and the other arm round your neck
                float grab = Mth.clamp(led[Lead.GRAB], 0, 1), face = Mth.clamp(led[Lead.FACE], 0, 1) * (1 - grab), gone = Mth.clamp(led[Lead.GONE], 0, 1) * (1 - grab) * (1 - face);
                w = w * (1 - grab) * (1 - face) * (1 - gone) + (Clip.HOLDS[i].equals("collar") ? grab : Clip.HOLDS[i].equals("cheek") ? face : Clip.HOLDS[i].equals(h == 0 ? "hair" : "neck") ? gone : 0);
            }
            if (w <= 0.001f) {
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
                    p = you.real ? you.point(you.belly, theirs * 3.3f, 2.9f, 0.1f) : you.point(you.chest, theirs * 4.6f, -1.4f, 0.4f);
                    // where two arms cross, one goes over the other
                    pole.set(mine, crossed(c, role, h, t) ? role == 0 ? 0.25f : -0.95f : -0.7f, -0.35f);
                    in = new Vector3f(-theirs, 0, 0);
                    to = new Vector3f(0, 0.15f, -1);
                }
                case "back" -> {
                    p = you.point(you.chest, theirs * 1.4f, 0.8f, -2.9f);
                    pole.set(mine, crossed(c, role, h, t) ? role == 0 ? 0.25f : -0.9f : -0.7f, -0.1f);
                    in = new Vector3f(0, 0, 1);
                    to = new Vector3f(-theirs, 0.35f, 0);
                }
                case "round" -> {
                    // all the way: one hand high up on their back, and the other low down
                    // their head is over that shoulder, so the left arm goes over, on the other side, and the right one under: and it's the same for them, so there's room for all four
                    p = you.point(you.chest, theirs * (h == 1 ? 0.9f : -0.5f), h == 1 ? 4.2f : 0.2f, you.real ? -2.05f : -2.6f);
                    pole.set(mine * (h == 1 ? 0.35f : 1), h == 1 ? 1 : -0.9f, 0);
                    in = new Vector3f(0, 0, 1);
                    to = new Vector3f(-theirs, h == 1 ? -1.1f : 0.3f, 0);
                }
                case "neck" -> {
                    // both arms over their shoulders, and loosely round their neck
                    p = you.real ? you.point(you.chest, theirs * 0.8f, 5.0f, -1.9f) : you.point(you.chest, theirs * 1.5f, 6.0f, -2.6f);
                    pole.set(mine * 0.9f, -0.35f, 0);
                    in = new Vector3f(0, -0.35f, 1);
                    to = new Vector3f(-theirs, -0.55f, -0.5f);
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
                case "beside" -> {
                    // side by side: between you, on your laps if you're sitting
                    own = true;
                    Vector3f ahead = me.root.transformDirection(new Vector3f(0, 0, 1));
                    ahead.y = 0;
                    ahead.normalize();
                    float hip = me.root.m31();
                    boolean sit = hip < 9;
                    p = new Vector3f(ahead).mul(sit ? 5.2f : 1.0f).add(0, sit ? hip + 2.0f : hip - 0.6f, 0);
                    pole.set(mine * 0.2f, -0.3f, -1);
                    in = new Vector3f(0, 0, 1);
                    to = new Vector3f(ahead).mul(sit ? 1 : 0.3f).add(0, sit ? -0.1f : -1, 0);
                }
                case "high" -> {
                    own = true;
                    p = new Vector3f(mine * 8.8f, 21.9f, 0).div(you.real ? sm : 1);
                    pole.set(mine * 0.3f, -1, 0);
                    in = new Vector3f(0, -0.05f, 1);
                    to = new Vector3f(mine * 0.42f, 1, 0.1f);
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
            if (drift != 0 && (Clip.HOLDS[i].equals("low") || Clip.HOLDS[i].equals("high"))) {
                p.x += drift / sm;
            }
            if (!own) {
                p.set(-p.x * sy / sm, p.y * sy / sm, -p.z * sy / sm);
            }
            if (in != null && you.real && me.real && (on == you.chest) && switch (Clip.HOLDS[i]) { case "back", "round", "shoulder", "neck", "waist" -> true; default -> false; }) {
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
            wide += AROUND[i] * w;
            high += w * switch (Clip.HOLDS[i]) { case "neck" -> 2.2f; case "round" -> h == 1 ? 2.2f : -0.8f; case "shoulder" -> 1.4f; case "waist", "back" -> -0.4f; default -> 0; };
            mineToo += own ? w : 0;
            weave += Clip.HOLDS[i].equals("low") || Clip.HOLDS[i].equals("high") || Clip.HOLDS[i].equals("beside") ? w : 0;
            all += w;
            x += p.x * w;
            y += p.y * w;
            z += p.z * w;
            px += pole.x * w;
            py += pole.y * w;
            pz += pole.z * w;
        }
        if (all > 0 && all < 1) {
            // on its way there, and on its way back, a hand goes round people and not through them
            x += mine * wide * 4 * (1 - all) * all;
            y += high * 4 * (1 - all) * all;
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
        if (all <= 0.001f) {
            return null;
        }
        me.keep(h);
        Grasp o = new Grasp();
        o.h = h;
        o.me = me;
        o.q = q_;
        o.own = mineToo > 0.5f * all;
        o.weave = weave > 0.5f * all;
        // the fingers of a hand that's holding on to something go further round than those of one that only lies there
        o.close = there > 0.5f ? 0.25f + 0.55f * lead[Lead.GRIP + h * Lead.HAND] : 0.25f + 0.008f * close / all;
        {
            Vector3f to = new Vector3f(x / all, y / all, z / all), pole = new Vector3f(px, py, pz).normalize();
            float k = Math.min(1, all) * much;
            if (flat > 0.3f && palm.lengthSquared() > 1.0E-4f && along.lengthSquared() > 1.0E-4f) {
                o.flat = true;
                o.palm = palm.normalize();
                o.along = along;
                me.lay(h, to, new Vector3f(o.palm), along, pole, k);
            } else {
                me.reach(h, to, pole, k);
            }
            o.to = to;
            o.from = new Vector3f(to);
            o.pole = pole;
            o.k = k;
        }
        return o;
    }
}
