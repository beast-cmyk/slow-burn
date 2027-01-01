package com.slowburn.client;

import com.slowburn.SlowBurn;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Vector3f;

import java.io.DataInputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Four fingers and a thumb, with three joints each, and room between them. Everything here is in the space of a right forearm: x is where
 * the palm looks, -y is where the fingers go, and z is where the thumb is. A left hand is the same thing seen in a mirror.
 */
final class Hand {
    /** What can be told about a finger: how far it's bent at the knuckle, in the middle and near the tip, and how far it's gone sideways, towards the thumb. In radians. */
    static final int FINGERS = 5, THUMB = 4;
    private static final int KNUCKLE = 0, MIDDLE = 1, LAST = 2, TIP = 3;

    /** For each side, what every place on the skin goes along with: which finger and how much, another and how much, and the joints further out. */
    private static int[][] index;
    private static byte[][] rig;

    private static synchronized void load(int places) {
        if (index != null) {
            return;
        }
        int[][] at = { new int[places], new int[places] };
        byte[][] r = new byte[2][];
        for (int s = 0; s < 2; s++) {
            Arrays.fill(at[s], -1);
        }
        try (DataInputStream in = new DataInputStream(Minecraft.getInstance().getResourceManager().open(new ResourceLocation(SlowBurn.ID, "hands.rig")))) {
            for (int s = 0; s < 2; s++) {
                int n = in.readUnsignedShort();
                r[s] = new byte[n * 7];
                for (int i = 0; i < n; i++) {
                    at[s][in.readUnsignedShort()] = i * 7;
                    in.readFully(r[s], i * 7, 7);
                }
            }
        } catch (IOException | RuntimeException e) {
            SlowBurn.LOG.error("Nobody has fingers", e);
            r[0] = r[1] = new byte[7];
        }
        rig = r;
        index = at;
    }

    static void forget() {
        ALL.clear();
        index = null;
    }

    // ------------------------------------------------------------------ whose hand it is

    private static final Map<String, Hand> ALL = new HashMap<>();
    /** The joints of each finger and its tip, the way it bends at each, which way is sideways, and how thick it is. */
    final Vector3f[][] joint = new Vector3f[FINGERS][4];
    private final Vector3f[] bends = new Vector3f[FINGERS], aside = new Vector3f[FINGERS];
    final float[][] thick = new float[FINGERS][3];
    /** How far each has to go sideways to lie next to the others, as they do when nobody's thinking about them. */
    final float[] calm = new float[FINGERS];
    /** The middle of the palm between its two sides, and half of how thick it is. */
    float mid = 0.14f, half = 0.32f;

    static Hand of(String who) {
        return ALL.computeIfAbsent(who, Hand::new);
    }

    private Hand(String who) {
        float[][] v = Flesh.forearm(who);
        load(v.length);
        float[][][] sum = new float[FINGERS][20][5];
        float lo = 9, hi = -9;
        for (int i = 0; i < v.length; i++) {
            if (v[i] == null) {
                continue;
            }
            if (v[i][1] < -4.85f && v[i][1] > -5.35f && Math.abs(v[i][2]) < 0.38f) {
                lo = Math.min(lo, v[i][0]);
                hi = Math.max(hi, v[i][0]);
            }
            int o = index[0][i];
            if (o >= 0) {
                int f = rig[0][o] & 255, r = rig[0][o + 6] & 255;
                if (f < FINGERS && r < 20) {
                    float[] s = sum[f][r];
                    s[0] += v[i][0];
                    s[1] += v[i][1];
                    s[2] += v[i][2];
                    s[3]++;
                }
            }
        }
        if (hi > lo) {
            mid = (lo + hi) / 2;
            half = (hi - lo) / 2;
        }
        for (int i = 0; i < v.length; i++) {
            int o = v[i] == null ? -1 : index[0][i];
            if (o >= 0) {
                int f = rig[0][o] & 255, r = rig[0][o + 6] & 255;
                if (f < FINGERS && r < 20 && sum[f][r][3] > 0) {
                    float[] s = sum[f][r];
                    s[4] += Math.sqrt(sq(v[i][0] - s[0] / s[3]) + sq(v[i][1] - s[1] / s[3]) + sq(v[i][2] - s[2] / s[3])) / s[3];
                }
            }
        }
        for (int f = 0; f < FINGERS; f++) {
            boolean thumb = f == THUMB;
            Vector3f tip = mean(sum[f][thumb ? 3 : 2]), last = mean(sum[f][8]), middle = mean(sum[f][thumb ? 13 : 12]), knuckle;
            if (thumb) {
                float k = half / 0.34f;
                knuckle = new Vector3f(0.30f * k, -4.72f, 0.55f * k);
            } else {
                // it begins inside the hand, a little behind where it parts from the next one
                Vector3f web = mean(sum[f][sum[f][15][3] > 0 ? 15 : 14]), d = new Vector3f(web).sub(middle);
                d = d.lengthSquared() < 1.0E-6f ? new Vector3f(-0.7f, 0.7f, 0) : d.normalize();
                knuckle = new Vector3f(middle).add(d.add(-0.12f, 0.3f, 0).normalize().mul(1.85f * middle.distance(last)));
            }
            joint[f] = new Vector3f[] { knuckle, middle, last, tip };
            Vector3f along = new Vector3f(middle).sub(knuckle).normalize(), z = thumb ? new Vector3f(0.6f, 0.78f, 0.06f) : new Vector3f(0, 0, 1);
            bends[f] = new Vector3f(z).sub(new Vector3f(along).mul(z.dot(along))).normalize();
            aside[f] = new Vector3f(bends[f]).cross(along).normalize();
            thick[f][0] = sum[f][thumb ? 14 : 13][4];
            thick[f][1] = sum[f][thumb ? 10 : 10][4];
            thick[f][2] = sum[f][thumb ? 5 : 5][4];
        }
        float[] slant = new float[THUMB];
        float mean = 0;
        for (int f = 0; f < THUMB; f++) {
            Vector3f d = new Vector3f(joint[f][TIP]).sub(joint[f][KNUCKLE]);
            slant[f] = (float) Math.atan2(d.z, Math.sqrt(d.x * d.x + d.y * d.y));
            mean += slant[f] / THUMB;
        }
        for (int f = 0; f < THUMB; f++) {
            calm[f] = (mean - slant[f]) * 0.62f;
        }
    }

    private static float sq(float x) {
        return x * x;
    }

    private static Vector3f mean(float[] s) {
        float n = Math.max(1, s[3]);
        return new Vector3f(s[0] / n, s[1] / n, s[2] / n);
    }

    // ------------------------------------------------------------------ what it does

    /** A hand that's closed this far, in degrees, and otherwise does nothing in particular. */
    float[][] grip(float r) {
        float[][] s = new float[FINGERS][];
        for (int f = 0; f < THUMB; f++) {
            float k = r * Mth.DEG_TO_RAD * (0.94f + 0.05f * f);
            s[f] = new float[] { 0.74f * k, 0.50f * k, 0.28f * k, calm[f] };
        }
        float k = Math.max(0, r) * Mth.DEG_TO_RAD;
        s[THUMB] = new float[] { 0.30f * k, 0.25f * k, 0.20f * k, 0 };
        return s;
    }

    /** One finger, from flat (-1) by way of how it hangs (0) to all the way round something (1). */
    static float[] curl(float u) {
        return u < 0 ? new float[] { 0.80f * u, 0.42f * u, 0.26f * u, 0 } : new float[] { 0.95f * u, 1.10f * u, 0.66f * u, 0 };
    }

    static float[][] mix(float[][] a, float[][] b, float k) {
        float[][] o = new float[FINGERS][4];
        for (int f = 0; f < FINGERS; f++) {
            for (int i = 0; i < 4; i++) {
                o[f][i] = a[f][i] + (b[f][i] - a[f][i]) * k;
            }
        }
        return o;
    }

    private static void turn(float[] p, Vector3f o, Vector3f n, float a) {
        float s = Mth.sin(a), c = Mth.cos(a), x = p[0] - o.x, y = p[1] - o.y, z = p[2] - o.z, d = (n.x * x + n.y * y + n.z * z) * (1 - c);
        p[0] = o.x + x * c + (n.y * z - n.z * y) * s + n.x * d;
        p[1] = o.y + y * c + (n.z * x - n.x * z) * s + n.y * d;
        p[2] = o.z + z * c + (n.x * y - n.y * x) * s + n.z * d;
    }

    /** One place on the skin of a hand, which goes along with its finger. */
    void skin(float[] p, int side, int place, float[][] s) {
        int o = index[side][place];
        if (o < 0) {
            return;
        }
        byte[] r = rig[side];
        int f = r[o] & 255, g = r[o + 2] & 255;
        float w = (r[o + 1] & 255) / 255f;
        if (g < FINGERS && r[o + 3] != 0) {
            // between two of them
            float v = (r[o + 3] & 255) / 255f, x = p[0], y = p[1], z = p[2];
            move(p, f, s[f], w, 0, 0);
            float a = p[0] - x, b = p[1] - y, c = p[2] - z;
            p[0] = x;
            p[1] = y;
            p[2] = z;
            move(p, g, s[g], v, 0, 0);
            p[0] += a;
            p[1] += b;
            p[2] += c;
            return;
        }
        move(p, f, s[f], w, (r[o + 4] & 255) / 255f, (r[o + 5] & 255) / 255f);
    }

    private void move(float[] p, int f, float[] s, float w, float mid, float end) {
        if (end > 0 && s[2] != 0) {
            turn(p, joint[f][LAST], bends[f], s[2] * end);
        }
        if (mid > 0 && s[1] != 0) {
            turn(p, joint[f][MIDDLE], bends[f], s[1] * mid);
        }
        if (s[0] != 0) {
            turn(p, joint[f][KNUCKLE], bends[f], s[0] * w);
        }
        if (s[3] != 0) {
            turn(p, joint[f][KNUCKLE], aside[f], s[3] * w);
        }
    }

    /** Where its joints and its tip are then. */
    Vector3f[] joints(int f, float[] s) {
        Vector3f[] o = new Vector3f[4];
        for (int i = 0; i < 4; i++) {
            Vector3f j = joint[f][i];
            float[] p = { j.x, j.y, j.z };
            move(p, f, s, 1, i > MIDDLE ? 1 : 0, i > LAST ? 1 : 0);
            o[i] = new Vector3f(p[0], p[1], p[2]);
        }
        return o;
    }

    /** From the space of a right forearm to where that is on this body: turned along the forearm, and bent at the wrist. */
    static Vector3f put(Doll d, int h, Vector3f p) {
        float s = h == 0 ? 1 : -1, x = p.x * s, y = p.y, z = p.z;
        Matrix3f w = d.swing[h];
        if (w != null) {
            float r = d.twist[h] * Mth.clamp((-y - 0.6f) / 3.0f, 0, 1), si = Mth.sin(r), co = Mth.cos(r), x0 = x, j = Mth.clamp((-y - 3.6f) / 1.0f, 0, 1);
            x = x0 * co + z * si;
            z = z * co - x0 * si;
            if (j > 0) {
                float u = y + 4.2f, x1 = w.m00() * x + w.m10() * u + w.m20() * z, y1 = w.m01() * x + w.m11() * u + w.m21() * z, z1 = w.m02() * x + w.m12() * u + w.m22() * z;
                x += (x1 - x) * j;
                y += (y1 - 4.2f - y) * j;
                z += (z1 - z) * j;
            }
        }
        return d.lower[h].transformPosition(new Vector3f(x, y, z));
    }
}
