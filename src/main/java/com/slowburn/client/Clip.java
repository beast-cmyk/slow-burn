package com.slowburn.client;

import com.slowburn.SlowBurn;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/** Something two bodies do together, or one does by itself, as it's written down in moves.txt. */
public final class Clip {
    /** What a hand can hold on to, on the other one's body or on its own. */
    public static final String[] HOLDS = { "cheek", "waist", "back", "shoulder", "hair", "chest", "low", "high", "collar", "face", "heart", "knee", "glass", "round", "lips", "under", "ear", "beside", "neck" };
    /** After the joints: how far their lips have found each other, then where each hand is, how far a mouth has found a forehead, and what's left between two mouths that haven't quite met. */
    public static final int MEET = Pose.N, RIGHT = MEET + 1, LEFT = RIGHT + HOLDS.length, ONTO = LEFT + HOLDS.length, GAP = ONTO + 1, TABLE = GAP + 1, SWAY = TABLE + 1, ALL = SWAY + 1;

    private static Map<String, Clip> all;
    public final int ticks;
    public final boolean loop;
    private final float[][][] track;

    /** Where it goes back to when it's over, if that isn't the beginning: what happens before that only happens once. */
    private final int from;

    private Clip(int ticks, boolean loop, int from, int roles) {
        this.ticks = ticks;
        this.loop = loop;
        this.from = from;
        this.track = new float[roles][ALL][];
    }

    public static void forget() {
        all = null;
    }

    public static Clip get(String name) {
        if (all == null) {
            all = new HashMap<>();
            try (BufferedReader in = Minecraft.getInstance().getResourceManager().openAsReader(new ResourceLocation(SlowBurn.ID, "moves.txt"))) {
                Clip c = null;
                String line;
                while ((line = in.readLine()) != null) {
                    String[] w = line.trim().split("\\s+");
                    if (w[0].isEmpty() || w[0].startsWith("#")) {
                        continue;
                    }
                    if (w[0].equals("clip")) {
                        c = new Clip(Integer.parseInt(w[2]), w.length > 3 && w[3].equals("loop"), w.length > 4 ? Integer.parseInt(w[4]) : 0, 2);
                        all.put(w[1], c);
                        continue;
                    }
                    int tick = Integer.parseInt(w[1]);
                    for (int i = 2; i < w.length; i++) {
                        int e = w[i].indexOf('=');
                        int joint = joint(w[i].substring(0, e));
                        float to = Float.parseFloat(w[i].substring(e + 1));
                        if (w[0].equals("a") || w[0].equals("ab")) {
                            c.key(0, joint, tick, to);
                        }
                        if (w[0].equals("b") || w[0].equals("ab")) {
                            c.key(1, joint, tick, to);
                        }
                    }
                }
            } catch (IOException e) {
                SlowBurn.LOG.error("Nobody knows how to move", e);
            }
        }
        return all.get(name);
    }

    private static int joint(String n) {
        if (n.equals("meet")) {
            return MEET;
        }
        if (n.equals("table")) {
            return TABLE;
        }
        if (n.equals("sway")) {
            return SWAY;
        }
        if (n.equals("gap")) {
            return GAP;
        }
        if (n.equals("onto")) {
            return ONTO;
        }
        if (n.startsWith("rh.") || n.startsWith("lh.")) {
            for (int i = 0; i < HOLDS.length; i++) {
                if (HOLDS[i].equals(n.substring(3))) {
                    return (n.charAt(0) == 'r' ? RIGHT : LEFT) + i;
                }
            }
        }
        return Pose.joint(n);
    }

    private void key(int role, int joint, int tick, float to) {
        float[] t = this.track[role][joint];
        if (t == null && tick > 0) {
            // nothing said about the start means that it starts from rest
            t = new float[2];
        }
        t = t == null ? new float[2] : Arrays.copyOf(t, t.length + 2);
        t[t.length - 2] = tick;
        t[t.length - 1] = to;
        this.track[role][joint] = t;
    }

    public boolean has(int role, int joint) {
        return this.track[role][joint] != null;
    }

    /** Where a joint is at some moment. Between two moments it starts slowly and ends slowly. */
    public float at(int role, int joint, float t) {
        float[] k = this.track[role][joint];
        if (k == null) {
            return 0;
        }
        if (this.loop && t >= this.ticks) {
            t = this.from + (t - this.from) % (this.ticks - this.from);
        }
        int n = k.length;
        if (t <= k[0]) {
            return k[1];
        }
        for (int i = 2; i < n; i += 2) {
            if (t < k[i]) {
                float s = (t - k[i - 2]) / (k[i] - k[i - 2]);
                s = s * s * (3 - 2 * s);
                return k[i - 1] + (k[i + 1] - k[i - 1]) * s;
            }
        }
        return k[n - 1];
    }

    /** Lay this over a pose: every joint that it says something about, this much. */
    public void over(int role, float t, float much, Pose q) {
        for (int i = 0; i < Pose.N; i++) {
            if (this.track[role][i] != null) {
                q.v[i] += (at(role, i, t) - q.v[i]) * much;
            }
        }
    }
}
