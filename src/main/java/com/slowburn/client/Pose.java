package com.slowburn.client;

import net.minecraft.util.Mth;

/** How a body is standing. Every number is one joint, so two of them can be mixed. Angles are in degrees, places in sixteenths. */
public final class Pose {
    /** where the whole body is: right, up, forward, and how it's turned */
    public static final int X = 0, Y = 1, Z = 2, YAW = 3, PITCH = 4, ROLL = 5;
    /** the trunk from the hips: bent forward, turned, to the side */
    public static final int TB = 6, TT = 7, TS = 8;
    /** the head: down, turned, to the side */
    public static final int HB = 9, HT = 10, HS = 11;
    /** the arms: forward and up, out to the side, turned about themselves, the elbow */
    public static final int RAF = 12, RAO = 13, RAT = 14, RE = 15, LAF = 16, LAO = 17, LAT = 18, LE = 19;
    /** the legs: forward, out, the knee */
    public static final int RLF = 20, RLO = 21, RK = 22, LLF = 23, LLO = 24, LK = 25;
    /** the face: lids 0 open to 1 shut, looking right, looking up, brows (up or down), brows (worried or cross), smile, open mouth, lips put forward, blush */
    public static final int LID = 26, GX = 27, GY = 28, BROW = 29, FROWN = 30, SMILE = 31, OPEN = 32, PUCKER = 33, BLUSH = 34;
    /** what the mouth does when it speaks or kisses: drawn wide, rounded, pressed shut, the lower lip drawn in */
    public static final int WIDE = 35, ROUND = 36, PRESS = 37, TUCK = 38;
    /** the right hand turned round, so that its palm is towards you, and bent back at the wrist */
    public static final int PALM = 39, WRIST = 40;
    /** fingers that close, on the right hand and on the left */
    public static final int RGRIP = 41, LGRIP = 42;
    public static final int N = 43;

    public final float[] v = new float[N];

    public Pose set(Pose o) {
        System.arraycopy(o.v, 0, v, 0, N);
        return this;
    }

    public Pose set(int k, float to) {
        v[k] = to;
        return this;
    }

    public Pose add(int k, float by) {
        v[k] += by;
        return this;
    }

    public Pose clear() {
        java.util.Arrays.fill(v, 0);
        return this;
    }

    /** Go some of the way to another. */
    public Pose mix(Pose o, float much) {
        for (int i = 0; i < N; i++) {
            v[i] = Mth.lerp(much, v[i], o.v[i]);
        }
        return this;
    }

    public Pose mix(Pose o, float much, int from, int to) {
        for (int i = from; i <= to; i++) {
            v[i] = Mth.lerp(much, v[i], o.v[i]);
        }
        return this;
    }

    public static int joint(String name) {
        for (int i = 0; i < NAMES.length; i++) {
            if (NAMES[i].equals(name)) {
                return i;
            }
        }
        throw new IllegalArgumentException("no joint called " + name);
    }

    private static final String[] NAMES = { "x", "y", "z", "yaw", "pitch", "roll", "tb", "tt", "ts", "hb", "ht", "hs", "raf", "rao", "rat", "re", "laf", "lao", "lat", "le", "rlf", "rlo", "rk", "llf", "llo", "lk",
            "lid", "gx", "gy", "brow", "frown", "smile", "open", "pucker", "blush", "wide", "round", "press", "tuck", "palm", "wrist", "rgrip", "lgrip" };
}
