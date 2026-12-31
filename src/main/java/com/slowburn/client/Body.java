package com.slowburn.client;

import com.slowburn.person.Mood;
import net.minecraft.util.Mth;

/** How somebody by themselves holds their body: standing, breathing, walking, and whatever else they're doing. */
final class Body {
    /** From the way the game says somebody is walking. */
    static void stand(Pose q, float swing, float much, float age, int seed, boolean her) {
        float[] v = q.v;
        float breath = Mth.sin(age * 0.075f + seed), slow = Mth.sin(age * 0.021f + seed * 1.7f), still = 1 - Math.min(1, much * 2.2f);
        v[Pose.TB] += breath * 0.7f + 1.0f;
        v[Pose.RAF] += 3 + breath * 1.0f;
        v[Pose.LAF] += 1 - breath * 1.0f;
        v[Pose.RAO] += 4 + breath * 0.5f;
        v[Pose.LAO] += 4 + breath * 0.5f;
        v[Pose.RE] += 11;
        v[Pose.LE] += 13;
        // the weight goes from one foot to the other
        v[Pose.X] += slow * 0.35f * still;
        v[Pose.ROLL] += slow * 1.1f * still;
        v[Pose.TS] -= slow * 1.6f * still;
        v[Pose.HS] += slow * 1.3f * still;
        v[Pose.RLO] -= slow * 1.6f * still;
        v[Pose.LLO] += slow * 1.6f * still;
        if (much > 0.01f) {
            float a = swing * 0.6662f, s = Mth.sin(a), c = Mth.cos(a), m = Math.min(1, much), run = Mth.clamp((much - 0.55f) * 2, 0, 1);
            v[Pose.RLF] += c * (34 + 16 * run) * m;
            v[Pose.LLF] -= c * (34 + 16 * run) * m;
            // a knee bends while its foot is off the ground
            v[Pose.RK] += (6 + 46 * Math.max(0, -s) * (0.75f + run)) * m;
            v[Pose.LK] += (6 + 46 * Math.max(0, s) * (0.75f + run)) * m;
            v[Pose.RAF] -= c * (24 + 26 * run) * m;
            v[Pose.LAF] += c * (24 + 26 * run) * m;
            v[Pose.RE] += (6 + 14 * Math.max(0, -c) + 52 * run) * m;
            v[Pose.LE] += (6 + 14 * Math.max(0, c) + 52 * run) * m;
            v[Pose.TT] += c * 6 * m;
            v[Pose.HT] -= c * 5 * m;
            v[Pose.TB] += (3 + 9 * run) * m;
            v[Pose.Y] += (Math.abs(c) * -0.55f) * m;
            if (her) {
                v[Pose.ROLL] += s * 2.2f * m;
                v[Pose.TS] -= s * 2.6f * m;
            }
        }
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
