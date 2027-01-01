package com.slowburn.client;

import com.slowburn.person.Mood;
import net.minecraft.util.Mth;

/** How somebody by themselves holds their body: standing, breathing, walking, and whatever else they're doing. */
final class Body {
    /** Somebody's own way of going about: how long their steps are, how much they bounce, sway and swing their arms, and how upright they are. */
    record Way(float stride, float bounce, float sway, float arms, float stoop) {
    }

    private static final Way[] OWN = {
            // Mira bustles, Cassian glides, Juno makes an entrance, Theo rolls as if there were a deck under him, Isla's in a hurry
            new Way(0.94f, 1.15f, 1.0f, 1.1f, 2), new Way(1.06f, 0.45f, 0.25f, 0.45f, -2.5f), new Way(1.0f, 0.95f, 1.7f, 0.9f, -2), new Way(1.08f, 0.9f, 1.6f, 0.75f, 2.5f), new Way(1.1f, 0.8f, 0.7f, 0.95f, 1),
            // Rafael saunters, Wren half skips, Dev looks at the ground, Nadia's on parade, Oren reads as he goes
            new Way(1.04f, 1.0f, 1.45f, 1.15f, -1), new Way(0.92f, 1.9f, 0.9f, 1.3f, -3), new Way(0.95f, 0.9f, 0.9f, 0.7f, 5), new Way(1.1f, 0.6f, 0.3f, 1.05f, -3), new Way(0.93f, 1.0f, 0.8f, 0.5f, 5.5f) };

    static Way way(com.slowburn.person.Who w) {
        return OWN[w.ordinal() % OWN.length];
    }

    /** Nobody in a crowd walks quite like anybody else. */
    static Way way(int seed) {
        return new Way(0.94f + 0.16f * noise(seed, 1), 0.6f + 0.8f * noise(seed, 2), 0.4f + 1.0f * noise(seed, 3), 0.6f + 0.6f * noise(seed, 4), -2 + 6 * noise(seed, 5));
    }

    private static float noise(int a, int b) {
        int h = a * 374761393 + b * 668265263;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65535f;
    }

    /** From the way the game says somebody is walking. */
    static void stand(Pose q, float swing, float much, float age, int seed, boolean her) {
        stand(q, swing, much, age, seed, her, way(seed), true);
    }

    static void stand(Pose q, float swing, float much, float age, int seed, boolean her, Way w, boolean hands) {
        float[] v = q.v;
        float breath = Mth.sin(age * 0.075f + seed), slow = Mth.sin(age * 0.021f + seed * 1.7f), still = 1 - Math.min(1, much * 2.2f);
        v[Pose.TB] += breath * 0.7f + 1.0f + w.stoop * 0.6f;
        v[Pose.HB] += w.stoop * 0.5f;
        v[Pose.RAF] += 3 + breath * 1.0f;
        v[Pose.LAF] += 1 - breath * 1.0f;
        v[Pose.RAO] += 4 + breath * 0.5f;
        v[Pose.LAO] += 4 + breath * 0.5f;
        v[Pose.RE] += 11;
        v[Pose.LE] += 13;
        // nobody stands like a post: the weight goes from one foot to the other
        sway(v, slow * 0.22f, still);
        if (still > 0.01f) {
            idle(v, age, seed, still, hands);
        }
        if (much > 0.01f) {
            float a = swing * 0.6662f, m = Math.min(1, much), run = Mth.clamp((much - 0.55f) * 2, 0, 1), c = Mth.cos(a), s = Mth.sin(a);
            leg(v, Pose.RLF, Pose.RK, a, m, run, w);
            leg(v, Pose.LLF, Pose.LK, a + Mth.PI, m, run, w);
            // arms come a little after the legs, and bend more on their way forward
            float r = Mth.cos(a + Mth.PI - 0.32f), l = Mth.cos(a - 0.32f), big = (19 + 30 * run) * w.arms * m;
            v[Pose.RAF] += (r + 0.12f) * big;
            v[Pose.LAF] += (l + 0.12f) * big;
            v[Pose.RE] += (8 + 15 * Math.max(0, r) * w.arms + 54 * run) * m;
            v[Pose.LE] += (8 + 15 * Math.max(0, l) * w.arms + 54 * run) * m;
            v[Pose.RAO] -= 2.5f * Math.max(0, r) * m;
            v[Pose.LAO] -= 2.5f * Math.max(0, l) * m;
            // the hips turn with the leg, the shoulders against it, and the head stays where it's looking
            v[Pose.TT] += c * 6.5f * m;
            v[Pose.HT] -= c * 6.2f * m;
            v[Pose.TB] += (2.5f + 9 * run) * m;
            // highest over the foot that carries them, lowest between two steps
            float drop = Math.abs(c) * Math.abs(c);
            v[Pose.Y] += (0.18f - drop * 0.62f) * w.bounce * m;
            v[Pose.HB] += (drop - 0.5f) * 1.6f * w.bounce * m;
            // and over to that foot, every time
            float side = s * w.sway * (her ? 1.15f : 0.85f);
            sway(v, side * 0.42f, m);
            v[Pose.ROLL] += side * 0.9f * m;
            v[Pose.TS] -= side * 1.5f * m;
            v[Pose.HS] += side * 0.5f * m;
        }
    }

    /** Over to their right by so much, with their feet where they were. */
    private static void sway(float[] v, float x, float much) {
        v[Pose.X] += x * much;
        v[Pose.ROLL] += x * 2.2f * much;
        v[Pose.TS] -= x * 3.4f * much;
        v[Pose.HS] += x * 2.6f * much;
        v[Pose.RLO] -= x * 4.9f * much;
        v[Pose.LLO] += x * 4.9f * much;
    }

    private static void leg(float[] v, int thigh, int knee, float p, float m, float run, Way w) {
        float c = Mth.cos(p), s = Mth.sin(p), lift = Math.max(0, -s);
        v[thigh] += (c * (27 + 19 * run) + Mth.cos(2 * p) * 3 + 4 + 7 * lift * (1 + run)) * w.stride * m;
        // it bends as it comes through, is nearly straight when the heel comes down, and gives a little as it takes the weight
        v[knee] += (4 + 47 * lift * (float) Math.sqrt(lift) * (0.85f + run) * (0.8f + 0.2f * w.bounce) + 11 * Math.max(0, s) * Math.max(0, c)) * m;
    }

    /** One way of standing after another, a good while each. */
    private static void idle(float[] v, float age, int seed, float much, boolean hands) {
        float long_ = 150 + 110 * noise(seed, 9), t = age / long_ + noise(seed, 8) * 20;
        int n = Mth.floor(t);
        float k = Mth.clamp((t - n) * long_ / 30, 0, 1);
        k = k * k * (3 - 2 * k);
        stance(v, which(seed, n - 1, hands), (1 - k) * much);
        stance(v, which(seed, n, hands), k * much);
    }

    private static int which(int seed, int n, boolean hands) {
        return (int) (noise(seed * 31 + 7, n + 100) * (hands ? 7.99f : 4.99f));
    }

    private static void stance(float[] v, int n, float k) {
        if (k < 0.001f) {
            return;
        }
        switch (n) {
            case 1, 5 -> {
                sway(v, 0.62f, k);
                v[Pose.LLF] += 9 * k;
                v[Pose.LK] += 17 * k;
                v[Pose.LLO] += 2 * k;
            }
            case 2, 6 -> {
                sway(v, -0.62f, k);
                v[Pose.RLF] += 9 * k;
                v[Pose.RK] += 17 * k;
                v[Pose.RLO] += 2 * k;
            }
            case 3 -> {
                // a foot in front, and half turned
                v[Pose.RLF] += 11 * k;
                v[Pose.RK] += 5 * k;
                v[Pose.LLF] -= 6 * k;
                v[Pose.LK] += 3 * k;
                v[Pose.TT] -= 7 * k;
                v[Pose.HT] += 6 * k;
            }
            default -> {
            }
        }
        if (n == 5) {
            // a hand on the hip that carries them
            v[Pose.RAF] -= 15 * k;
            v[Pose.RAO] += 34 * k;
            v[Pose.RE] += 68 * k;
            v[Pose.RAT] -= 30 * k;
        } else if (n == 6) {
            // one hand round the other arm
            v[Pose.RAF] += 20 * k;
            v[Pose.RE] += 78 * k;
            v[Pose.RAO] -= 18 * k;
            v[Pose.RAT] -= 24 * k;
        } else if (n == 7) {
            // both in front of them
            v[Pose.RAF] += 14 * k;
            v[Pose.LAF] += 15 * k;
            v[Pose.RE] += 44 * k;
            v[Pose.LE] += 40 * k;
            v[Pose.RAO] -= 13 * k;
            v[Pose.LAO] -= 13 * k;
        }
    }

    /** Turning on the spot takes steps as well; and a corner, or a sudden start, goes through the whole of them. */
    static void turn(Pose q, float phase, float much, float spin, float start) {
        float[] v = q.v;
        float r = Math.max(0, Mth.sin(phase)) * much, l = Math.max(0, -Mth.sin(phase)) * much;
        v[Pose.RLF] += 15 * r;
        v[Pose.RK] += 32 * r;
        v[Pose.LLF] += 15 * l;
        v[Pose.LK] += 32 * l;
        v[Pose.Y] -= 0.14f * (r + l);
        v[Pose.ROLL] += Mth.clamp(spin, -1, 1) * 3.2f;
        v[Pose.TT] += Mth.clamp(spin, -1, 1) * 5;
        v[Pose.TB] += Mth.clamp(start, -1, 1) * 5;
    }

    /** Where they look, and what it does to the shoulders. */
    static void look(Pose q, float yaw, float pitch) {
        q.v[Pose.HT] += Mth.clamp(yaw, -70, 70) * 0.82f;
        q.v[Pose.TT] += Mth.clamp(yaw, -70, 70) * 0.18f;
        q.v[Pose.HB] += Mth.clamp(pitch, -50, 50) * 0.9f;
    }

    static void face(Pose q, Mood m, float age, int seed) {
        float[] v = q.v;
        v[Pose.LID] += m.lid;
        v[Pose.GY] += m.up;
        v[Pose.BROW] += m.brow;
        v[Pose.FROWN] += m.frown;
        v[Pose.SMILE] += m.smile;
        v[Pose.BLUSH] += m.blush;
        if (m == Mood.SHY || m == Mood.SAD) {
            v[Pose.HB] += 9;
            v[Pose.HS] += 4;
        }
        if (m == Mood.HAPPY) {
            v[Pose.OPEN] += 0.16f;
        } else if (m == Mood.STARTLED || m == Mood.FLUSTERED) {
            v[Pose.OPEN] += m == Mood.STARTLED ? 0.34f : 0.14f;
        }
        blink(q, age, seed);
    }

    /** Every few seconds, and now and then twice. The eyes wander a little as well. */
    static void blink(Pose q, float age, int seed) {
        float t = (age + seed * 37) % 94, u = (age + seed * 37) % 282 - 98, k = Math.max(lid(t), lid(u));
        if (k > 0) {
            q.v[Pose.LID] = Math.max(q.v[Pose.LID], Mth.lerp(k, Math.max(0, q.v[Pose.LID]), 1));
        }
    }

    /** Lids fall quickly, and take longer to come up again. */
    private static float lid(float t) {
        float k = t < 0 || t > 5.5f ? 0 : t < 1.4f ? t / 1.4f : t < 2.1f ? 1 : 1 - (t - 2.1f) / 3.4f;
        return k * k * (3 - 2 * k);
    }

    private Body() {
    }
}
