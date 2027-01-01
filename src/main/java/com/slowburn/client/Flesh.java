package com.slowburn.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.slowburn.SlowBurn;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;

/**
 * Real people. Their bodies, faces, hands and eyes, and everything that a face can do, are MakeHuman's, which anybody may use (CC0);
 * they've been brought into the pose and the proportions of a {@link Doll}, and here they're bent along with it.
 */
final class Flesh {
    /** What a face can do, in the order that it's in the file. */
    private static final int SHUT = 0, WIDE_EYED = 1, SLIT = 2, BROW_DOWN = 3, BROW_UP = 4, BROW_IN = 5, SMILE = 6, SAD = 7, OPEN = 8, PRESS = 9, KISS = 10, ROUND = 11, PART = 12, STRETCH = 13, GRIN = 14, SHOW = 15, CHEEKS = 16;

    // ------------------------------------------------------------------ what's in the file

    private record Level(int[] face, int[] bare, byte[] bareAt, int[] cloth, byte[] clothAt, int[] places) {
    }

    private record Ball(float[] at, float[] uv, int[] quads) {
    }

    private record Someone(String id, boolean her, float[] at, float[][] moves, float[] marks, int tone, float[] blush) {
    }

    private static int places, corners;
    private static byte[] part, much;
    private static final float[][] SHADE = new float[2][];
    private static int[] where;
    private static float[] uv, thin;
    private static final Level[] LEVELS = new Level[3];
    private static final int[][] LAID = new int[4][];
    private static final Ball[] EYES = new Ball[2];
    private static int[][] moved;
    private static final Map<String, Someone> ALL = new HashMap<>();
    private static Map<String, int[]> cloth;
    // the ones that are being drawn right now
    private static float[] pos, nor;

    static void forget() {
        RELIEF.clear();
        DOTS.clear();
        Hand.forget();
        Solid.forget();
        ALL.clear();
        cloth = null;
    }

    private static int[] shorts(ByteBuffer b, int n) {
        int[] o = new int[n];
        for (int i = 0; i < n; i++) {
            o[i] = b.getShort() & 0xFFFF;
        }
        return o;
    }

    private static float[] floats(ByteBuffer b, int n) {
        float[] o = new float[n];
        for (int i = 0; i < n; i++) {
            o[i] = b.getFloat();
        }
        return o;
    }

    private static byte[] bytes(ByteBuffer b, int n) {
        byte[] o = new byte[n];
        b.get(o);
        return o;
    }

    private static Someone get(String id) {
        if (ALL.isEmpty()) {
            try (InputStream in = Minecraft.getInstance().getResourceManager().open(new ResourceLocation(SlowBurn.ID, "folk.flesh"))) {
                read(ByteBuffer.wrap(in.readAllBytes()));
            } catch (IOException | RuntimeException e) {
                SlowBurn.LOG.error("Nobody has a body", e);
                ALL.put("", new Someone("", true, new float[0], new float[0][], new float[0], 0, new float[0]));
            }
        }
        return ALL.get(id);
    }

    private static void read(ByteBuffer b) {
        places = b.getInt();
        corners = b.getInt();
        int people = b.getInt();
        part = bytes(b, places * 3);
        much = bytes(b, places * 3);
        for (int h = 0; h < 2; h++) {
            SHADE[h] = new float[places * 3];
            for (int i = 0; i < places * 3; i++) {
                SHADE[h][i] = (b.get() & 255) / 255f;
            }
        }
        where = shorts(b, corners);
        uv = floats(b, corners * 2);
        for (int l = 0; l < 3; l++) {
            int[] f = shorts(b, b.getInt() * 4), s = shorts(b, b.getInt() * 4), c = shorts(b, b.getInt() * 4);
            byte[] sa = bytes(b, s.length / 4), ca = bytes(b, c.length / 4);
            LEVELS[l] = new Level(f, s, sa, c, ca, null);
        }
        for (int i = 0; i < 4; i++) {
            LAID[i] = shorts(b, b.getInt() * 4);
        }
        // women's sleeves are a sixteenth narrower in front and behind, on the picture as well
        thin = uv.clone();
        for (int l = 0; l < 3; l++) {
            Level k = LEVELS[l];
            for (int i = 0; i < k.cloth.length; i++) {
                int limb = k.clothAt[i / 4] / 12, c = k.cloth[i];
                if (limb == 1 || limb == 2) {
                    float o = limb == 1 ? 40 : 32, x = uv[c * 2] * 64 - o;
                    x = x < 4 ? x : x < 8 ? 4 + (x - 4) * 0.75f : x < 12 ? x - 1 : 11 + (x - 12) * 0.75f;
                    thin[c * 2] = (o + x) / 64;
                }
            }
        }
        for (int l = 0; l < 3; l++) {
            boolean[] used = new boolean[places];
            Level k = LEVELS[l];
            for (int[] a : new int[][] { k.face, k.bare, k.cloth, l < 2 ? LAID[0] : null, l < 2 ? LAID[1] : null, l < 2 ? LAID[2] : null, l < 1 ? LAID[3] : null }) {
                if (a != null) {
                    for (int c : a) {
                        used[where[c]] = true;
                    }
                }
            }
            int n = 0;
            for (boolean u : used) {
                n += u ? 1 : 0;
            }
            int[] at = new int[n];
            n = 0;
            for (int i = 0; i < places; i++) {
                if (used[i]) {
                    at[n++] = i;
                }
            }
            LEVELS[l] = new Level(k.face, k.bare, k.bareAt, k.cloth, k.clothAt, at);
        }
        for (int i = 0; i < 2; i++) {
            int n = b.getInt(), q = b.getInt();
            EYES[i] = new Ball(floats(b, n * 3), floats(b, n * 2), shorts(b, q * 4));
        }
        moved = new int[b.getInt()][];
        for (int i = 0; i < moved.length; i++) {
            moved[i] = shorts(b, b.getInt());
        }
        for (int i = 0; i < people; i++) {
            int len = b.get();
            boolean her = b.get() != 0;
            String id = new String(bytes(b, len), java.nio.charset.StandardCharsets.US_ASCII);
            float[] at = new float[places * 9];
            for (int j = 0; j < at.length; j++) {
                at[j] = b.getShort() / 1000f;
            }
            float[][] m = new float[moved.length][];
            for (int j = 0; j < m.length; j++) {
                m[j] = new float[moved[j].length * 3];
                for (int e = 0; e < m[j].length; e++) {
                    m[j][e] = b.getShort() / 4000f;
                }
            }
            float[] marks = floats(b, MARKS);
            // where the blood goes when somebody blushes
            float[] blush = new float[places];
            for (int j = 0; j < places; j++) {
                for (int e = 0; e < 3; e++) {
                    if (part[j * 3 + e] == 2 && (much[j * 3 + e] & 255) > 200) {
                        float x = Math.abs(at[j * 9 + e * 3]) - 1.62f, y = at[j * 9 + e * 3 + 1] - 2.35f, z = at[j * 9 + e * 3 + 2];
                        blush[j] = z < 1 ? 0 : (float) Math.exp(-(x * x / 1.0f + y * y / 0.70f));
                    }
                }
            }
            ALL.put(id, new Someone(id, her, at, m, marks, b.getInt(), blush));
        }
        pos = new float[places * 3];
        nor = new float[places * 3];
    }

    /** For the body, both arms and both legs: twelve rows each, first what the clothes hide, then where there's a second layer. */
    static int[] cloth(String wear) {
        if (cloth == null) {
            cloth = new HashMap<>();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(Minecraft.getInstance().getResourceManager().open(new ResourceLocation(SlowBurn.ID, "cloth.txt"))))) {
                String l;
                while ((l = r.readLine()) != null) {
                    String[] a = l.trim().split(" ");
                    int[] n = new int[10];
                    for (int i = 0; i < 10 && i + 1 < a.length; i++) {
                        n[i] = Integer.parseInt(a[i + 1]);
                    }
                    cloth.put(a[0], n);
                }
            } catch (IOException | RuntimeException e) {
                SlowBurn.LOG.error("Nobody knows how the clothes are cut", e);
            }
        }
        return cloth.getOrDefault(wear, new int[10]);
    }

    // ------------------------------------------------------------------ marks: where things are on somebody

    private static final int MARKS = 273, EYE_X = 0, EYE_R = 3, MOUTH_Y = 4, MOUTH_Z = 5, KISS_Z = 6, KISS_Y = 7, EAR = 8, BRIDGE = 11, LID_X = 12, LID_Y = 13, WAIST = 14, FRONT = 14 + 51;

    /** Where the lips are, in the space of the head, when they're put forward this much. */
    static org.joml.Vector3f mouth(String id, float pout) {
        Someone s = get(id);
        return s == null || s.marks.length < MARKS ? new org.joml.Vector3f(0, 1.17f, 4.4f + 0.3f * pout) : new org.joml.Vector3f(0, Mth.lerp(pout, s.marks[MOUTH_Y], s.marks[KISS_Y]), Mth.lerp(pout, s.marks[MOUTH_Z], s.marks[KISS_Z]));
    }

    static float mark(String id, int i) {
        Someone s = get(id);
        return s == null || s.marks.length < MARKS ? 0 : s.marks[i];
    }

    static float[] ear(String id) {
        return new float[] { mark(id, EAR), mark(id, EAR + 1), mark(id, EAR + 2) };
    }

    static float[] eye(String id) {
        return new float[] { mark(id, LID_X), mark(id, LID_Y), mark(id, EYE_X + 2) + mark(id, EYE_R), mark(id, BRIDGE) };
    }

    /** Half as wide as somebody is so high up, standing; how far they come forward there, and how far back. */
    static float[] around(String id, float y) {
        float k = Mth.clamp((y - 12) * 2, 0, 15.99f);
        int i = (int) k;
        float[] o = new float[3];
        for (int j = 0; j < 3; j++) {
            o[j] = Mth.lerp(k - i, mark(id, WAIST + i * 3 + j), mark(id, WAIST + i * 3 + 3 + j));
        }
        return o;
    }

    /** How far forward their chest is, at x and y in the space of the chest. */
    static float front(String id, float x, float y) {
        float a = Mth.clamp((x + 3) * 2, 0, 11.99f), b = Mth.clamp((24.5f - 18 - y) * 2, 0, 14.99f);
        int i = (int) a, j = (int) b;
        a -= i;
        b -= j;
        int o = FRONT + j * 13 + i;
        return Mth.lerp(b, Mth.lerp(a, mark(id, o), mark(id, o + 1)), Mth.lerp(a, mark(id, o + 13), mark(id, o + 14)));
    }

    private static final Map<String, float[]> RELIEF = new HashMap<>();
    private static final int WIDE = 31, TALL = 37;

    /** How far forward somebody's face comes, at x and y in the space of the head, and which way it looks there. */
    static float[] relief(String id, float x, float y) {
        float z = deep(id, x, y), a = (deep(id, x + 0.35f, y) - deep(id, x - 0.35f, y)) / 0.7f, b = (deep(id, x, y + 0.35f) - deep(id, x, y - 0.35f)) / 0.7f, l = (float) Math.sqrt(a * a + b * b + 1);
        return new float[] { z, -a / l, -b / l, 1 / l };
    }

    private static float deep(String id, float x, float y) {
        float[] g = RELIEF.computeIfAbsent(id, Flesh::feel);
        float a = Mth.clamp((x + 3.75f) * 4, 0, WIDE - 1.01f), b = Mth.clamp((y + 1) * 4, 0, TALL - 1.01f);
        int i = (int) a, j = (int) b, o = j * WIDE + i;
        a -= i;
        b -= j;
        return Mth.lerp(b, Mth.lerp(a, g[o], g[o + 1]), Mth.lerp(a, g[o + WIDE], g[o + WIDE + 1]));
    }

    /** Go over a face once, to know it by heart. */
    private static float[] feel(String id) {
        Someone s = get(id);
        float[] g = new float[WIDE * TALL];
        java.util.Arrays.fill(g, -9);
        if (s != null) {
            for (int i = 0; i < places && i * 9 < s.at.length; i++) {
                for (int e = 0; e < 3; e++) {
                    int o = i * 9 + e * 3;
                    if (part[i * 3 + e] != 2 || (much[i * 3 + e] & 255) < 200 || s.at[o + 2] < 0.4f) {
                        continue;
                    }
                    float a = (s.at[o] + 3.75f) * 4, b = (s.at[o + 1] + 1) * 4;
                    for (int j = (int) b - 1; j <= (int) b + 2; j++) {
                        for (int k = (int) a - 1; k <= (int) a + 2; k++) {
                            if (j >= 0 && j < TALL && k >= 0 && k < WIDE && (j - b) * (j - b) + (k - a) * (k - a) < 1.7f) {
                                g[j * WIDE + k] = Math.max(g[j * WIDE + k], s.at[o + 2]);
                            }
                        }
                    }
                }
            }
        }
        for (int i = 0; i < g.length; i++) {
            // round the side of it, where there's nothing that looks forward
            if (g[i] < -8) {
                float x = (i % WIDE) / 4f - 3.75f, y = i / WIDE / 4f - 1;
                g[i] = Math.max(0.2f, 4.2f * (float) Math.sqrt(Math.max(0, 1 - x * x / 14.5f - (y - 3.4f) * (y - 3.4f) / 30)));
            }
        }
        for (int n = 0; n < 2; n++) {
            float[] o = g.clone();
            for (int j = 1; j < TALL - 1; j++) {
                for (int i = 1; i < WIDE - 1; i++) {
                    int k = j * WIDE + i;
                    g[k] = o[k] * 0.4f + (o[k - 1] + o[k + 1] + o[k - WIDE] + o[k + WIDE]) * 0.15f;
                }
            }
        }
        return g;
    }

    static int tone(String id) {
        Someone s = get(id);
        return s == null ? 0xE6BC96 : s.tone;
    }

    // ------------------------------------------------------------------ one of them, now

    private final Someone s;
    private final Level l;
    private final int lod;
    private final Doll d;
    private final float[] v;
    private final Matrix4f m;
    private final Matrix3f n;
    private final int light, over;

    private Flesh(Someone s, Doll d, Pose q, PoseStack p, int light, int over, int lod) {
        this.s = s;
        this.d = d;
        this.v = q.v;
        this.lod = lod;
        this.l = LEVELS[lod];
        this.m = p.last().pose();
        this.n = p.last().normal();
        this.light = light;
        this.over = over;
        this.bend();
        this.smile();
    }

    /** Somebody in this pose. Draw all of them before asking for the next. */
    static Flesh of(String id, Doll d, Pose q, PoseStack p, int light, int over, int lod) {
        Someone s = get(id);
        return s == null || s.at.length == 0 ? null : new Flesh(s, d, q, p, light, over, lod);
    }

    private static final float[][] M = new float[11][12];
    private static final float[] P = new float[3];

    private static final Map<String, float[]> DOTS = new HashMap<>();

    /** Places all over somebody's head and neck, in the space of the head, three numbers for each: enough of them to know when it runs into something. */
    static float[] dots(String id) {
        return DOTS.computeIfAbsent(id, n -> {
            Someone s = get(n);
            java.util.HashSet<Long> been = new java.util.HashSet<>();
            float[] o = new float[3000];
            int c = 0;
            for (int i = 0; s != null && i < places && i * 9 < s.at.length && c < o.length; i++) {
                for (int e = 0; e < 3; e++) {
                    if (part[i * 3 + e] == 2 && (much[i * 3 + e] & 255) > 190) {
                        float x = s.at[i * 9 + e * 3], y = s.at[i * 9 + e * 3 + 1], z = s.at[i * 9 + e * 3 + 2], g = z > 1.5f && Math.abs(x) < 2.4f ? 0.42f : 0.8f;
                        if (x * x / 16 + (y - 3.4f) * (y - 3.4f) / 42 + z * z / 34 > 0.3f && been.add(Math.round(x / g) * 1000003L + Math.round(y / g) * 1009L + Math.round(z / g))) {
                            o[c++] = x;
                            o[c++] = y;
                            o[c++] = z;
                        }
                    }
                }
            }
            return java.util.Arrays.copyOf(o, c);
        });
    }

    /** The skin of a right forearm and a right hand, in its own space; nothing where there's something else. */
    static float[][] forearm(String id) {
        Someone s = get(id);
        float[][] o = new float[places][];
        for (int i = 0; s != null && i < places && i * 9 < s.at.length; i++) {
            for (int e = 0; e < 3; e++) {
                if (part[i * 3 + e] == 5 && (much[i * 3 + e] & 255) > 120) {
                    o[i] = new float[] { s.at[i * 9 + e * 3], s.at[i * 9 + e * 3 + 1], s.at[i * 9 + e * 3 + 2] };
                }
            }
        }
        return o;
    }

    private static void put(float[] o, Matrix4f m) {
        o[0] = m.m00();
        o[1] = m.m10();
        o[2] = m.m20();
        o[3] = m.m30();
        o[4] = m.m01();
        o[5] = m.m11();
        o[6] = m.m21();
        o[7] = m.m31();
        o[8] = m.m02();
        o[9] = m.m12();
        o[10] = m.m22();
        o[11] = m.m32();
    }

    private void bend() {
        put(M[0], d.belly);
        put(M[1], d.chest);
        put(M[2], d.head);
        put(M[3], d.upper[0]);
        put(M[4], d.upper[1]);
        put(M[5], d.lower[0]);
        put(M[6], d.lower[1]);
        put(M[7], d.upper[2]);
        put(M[8], d.upper[3]);
        put(M[9], d.lower[2]);
        put(M[10], d.lower[3]);
        float[] at = s.at;
        // a wrist turns over a little at a time, from the elbow down
        float palm = v[Pose.PALM] * Mth.DEG_TO_RAD, wrist = v[Pose.WRIST] * Mth.DEG_TO_RAD;
        Hand hand = Hand.of(s.id);
        float[][] right = d.fingers(0, v), left = d.fingers(1, v);
        for (int i : l.places) {
            float x = 0, y = 0, z = 0;
            for (int e = 0; e < 3; e++) {
                int w = much[i * 3 + e] & 255;
                if (w == 0) {
                    break;
                }
                float[] k = M[part[i * 3 + e]];
                float c = w / 255f;
                int o = i * 9 + e * 3;
                float a = at[o], b = at[o + 1], f = at[o + 2];
                if (palm != 0 && part[i * 3 + e] == 5) {
                    float r = palm * Mth.clamp((-b - 0.6f) / 3.0f, 0, 1), si = Mth.sin(r), co = Mth.cos(r), a0 = a;
                    a = a0 * co + f * si;
                    f = f * co - a0 * si;
                    r = wrist * Mth.clamp((-b - 3.7f) / 1.1f, 0, 1);
                    si = Mth.sin(r);
                    co = Mth.cos(r);
                    float b0 = b + 4.2f;
                    b = b0 * co + f * si - 4.2f;
                    f = f * co - b0 * si;
                }
                int p = part[i * 3 + e];
                if (b < -4.2f && (p == 5 || p == 6)) {
                    // every finger bends where it's got joints
                    float s = p == 5 ? 1 : -1;
                    P[0] = a * s;
                    P[1] = b;
                    P[2] = f;
                    hand.skin(P, p - 5, i, p == 5 ? right : left);
                    a = P[0] * s;
                    b = P[1];
                    f = P[2];
                }
                if ((p == 5 || p == 6) && d.swing[p - 5] != null) {
                    float r = d.twist[p - 5] * Mth.clamp((-b - 0.6f) / 3.0f, 0, 1), si = Mth.sin(r), co = Mth.cos(r), a0 = a, j = Mth.clamp((-b - 3.6f) / 1.0f, 0, 1);
                    a = a0 * co + f * si;
                    f = f * co - a0 * si;
                    if (j > 0) {
                        Matrix3f h = d.swing[p - 5];
                        float u = b + 4.2f, a1 = h.m00() * a + h.m10() * u + h.m20() * f, b1 = h.m01() * a + h.m11() * u + h.m21() * f, f1 = h.m02() * a + h.m12() * u + h.m22() * f;
                        a += (a1 - a) * j;
                        b += (b1 - 4.2f - b) * j;
                        f += (f1 - f) * j;
                    }
                }
                x += c * (k[0] * a + k[1] * b + k[2] * f + k[3]);
                y += c * (k[4] * a + k[5] * b + k[6] * f + k[7]);
                z += c * (k[8] * a + k[9] * b + k[10] * f + k[11]);
            }
            pos[i * 3] = x;
            pos[i * 3 + 1] = y;
            pos[i * 3 + 2] = z;
        }
    }

    private void move(int w, float k) {
        if (Math.abs(k) < 0.004f) {
            return;
        }
        int[] at = moved[w];
        float[] by = s.moves[w], h = M[2];
        for (int i = 0; i < at.length; i++) {
            float a = by[i * 3] * k, b = by[i * 3 + 1] * k, c = by[i * 3 + 2] * k;
            int o = at[i] * 3;
            pos[o] += h[0] * a + h[1] * b + h[2] * c;
            pos[o + 1] += h[4] * a + h[5] * b + h[6] * c;
            pos[o + 2] += h[8] * a + h[9] * b + h[10] * c;
        }
    }

    /** What the face is doing, put together from what faces can do. */
    private void smile() {
        float lid = v[Pose.LID], gy = Mth.clamp(v[Pose.GY], -1, 1), smile = Mth.clamp(v[Pose.SMILE], -1, 1.2f), up = Math.max(0, smile), open = Mth.clamp(v[Pose.OPEN], 0, 1.1f), kiss = Mth.clamp(v[Pose.PUCKER], 0, 1), press = Mth.clamp(v[Pose.PRESS], 0, 1), wide = Mth.clamp(v[Pose.WIDE], -0.5f, 1), brow = Mth.clamp(v[Pose.BROW], -1, 1.4f), frown = Mth.clamp(v[Pose.FROWN], -1, 1);
        float shut = Mth.clamp(lid, 0, 1), down = Math.max(0, -gy) * 0.34f;
        // lids go along with where the eyes look
        shut = Math.min(1, shut + (1 - shut) * down);
        move(SHUT, shut * (1 - 0.25f * up * (1 - shut)));
        move(WIDE_EYED, (1 - shut) * (Math.max(0, -lid) * 0.9f + Math.max(0, gy) * 0.35f + Math.max(0, brow - 0.7f) * 0.3f));
        move(SLIT, (1 - shut) * (0.24f * up + 0.16f * Math.max(0, frown)));
        move(BROW_DOWN, Math.max(0, frown) * 0.85f + Math.max(0, -brow) * 0.5f);
        move(BROW_UP, Math.max(0, brow) * 0.75f);
        move(BROW_IN, Math.max(0, -frown) * 0.85f + Math.max(0, brow) * 0.45f + Math.max(0, -smile) * 0.3f);
        float round = Mth.clamp(v[Pose.ROUND], 0, 1), free = 1 - kiss * 0.85f;
        // a mouth that's open and glad shows its teeth
        float grin = up * Math.min(1, open * 1.6f) * free;
        move(SMILE, (up * 0.62f - grin * 0.30f) * free);
        move(GRIN, grin * 0.60f);
        move(CHEEKS, up * 0.30f);
        move(SAD, Math.max(0, -smile) * 0.55f * free);
        move(OPEN, open * (0.50f - 0.12f * round) * (1 - 0.35f * kiss));
        move(PRESS, press * 0.75f * (1 - open) + Mth.clamp(v[Pose.TUCK], 0, 1) * 0.35f * (1 - 0.6f * kiss));
        move(KISS, kiss * 0.95f);
        move(ROUND, round * 0.70f * free);
        move(STRETCH, Math.max(0, wide) * 0.34f * free + up * 0.16f);
        move(SHOW, Math.max(0, wide) * Math.min(1, open * 2) * 0.12f * free);
        move(PART, Math.min(1, open * 3) * 0.20f + kiss * open * 0.25f);
    }

    private static void smooth(int[]... lists) {
        for (int[] q : lists) {
            for (int c : q) {
                int o = where[c] * 3;
                nor[o] = nor[o + 1] = nor[o + 2] = 0;
            }
        }
        for (int[] q : lists) {
            for (int i = 0; i < q.length; i += 4) {
                int a = where[q[i]] * 3, b = where[q[i + 1]] * 3, c = where[q[i + 2]] * 3, e = where[q[i + 3]] * 3;
                float x1 = pos[c] - pos[a], y1 = pos[c + 1] - pos[a + 1], z1 = pos[c + 2] - pos[a + 2], x2 = pos[e] - pos[b], y2 = pos[e + 1] - pos[b + 1], z2 = pos[e + 2] - pos[b + 2];
                float x = y1 * z2 - z1 * y2, y = z1 * x2 - x1 * z2, z = x1 * y2 - y1 * x2;
                nor[a] += x;
                nor[a + 1] += y;
                nor[a + 2] += z;
                nor[b] += x;
                nor[b + 1] += y;
                nor[b + 2] += z;
                nor[c] += x;
                nor[c + 1] += y;
                nor[c + 2] += z;
                if (e != c) {
                    nor[e] += x;
                    nor[e + 1] += y;
                    nor[e + 2] += z;
                }
            }
        }
        for (int[] q : lists) {
            for (int c : q) {
                int o = where[c] * 3;
                float k = nor[o] * nor[o] + nor[o + 1] * nor[o + 1] + nor[o + 2] * nor[o + 2];
                if (k > 1.0E-12f && Math.abs(k - 1) > 1.0E-4f) {
                    k = 1 / (float) Math.sqrt(k);
                    nor[o] *= k;
                    nor[o + 1] *= k;
                    nor[o + 2] *= k;
                }
            }
        }
    }

    /** Whether what's drawn catches the light whichever way it's turned, like teeth do, which are wet. */
    private boolean glow;

    private void corner(VertexConsumer to, int c, float r, float g, float b, float a, float fat) {
        int o = where[c] * 3;
        if (glow) {
            to.vertex(m, pos[o], pos[o + 1], pos[o + 2]).color(r, g, b, a).uv(uv[c * 2], uv[c * 2 + 1]).overlayCoords(over).uv2(light).normal(n, 0.1f, 0.62f, 0.55f).endVertex();
            return;
        }
        to.vertex(m, pos[o] + nor[o] * fat, pos[o + 1] + nor[o + 1] * fat, pos[o + 2] + nor[o + 2] * fat).color(r, g, b, a).uv(uv[c * 2], uv[c * 2 + 1]).overlayCoords(over).uv2(light).normal(n, nor[o], nor[o + 1], nor[o + 2]).endVertex();
    }

    /** Skin: a face with a picture of its own, and the rest in the same colour. What the clothes hide, or a skirt, isn't drawn. */
    void skin(MultiBufferSource to, String picture, int tone, int[] hide, float skirt) {
        smooth(l.face, l.bare);
        float[] sh = SHADE[s.her ? 1 : 0];
        float hot = Mth.clamp(v[Pose.BLUSH], 0, 1) * 0.19f;
        VertexConsumer t = to.getBuffer(RenderType.entityCutoutNoCull(Painter.folk("hd_" + picture)));
        for (int c : l.face) {
            int i = where[c], o = i * 3;
            float k = hot * s.blush[i];
            corner(t, c, sh[o], sh[o + 1] * (1 - k), sh[o + 2] * (1 - 0.8f * k), 1, 0);
        }
        bare(to, tone, hide, skirt, false);
    }

    /** Only a face and a neck, whose picture was made for skin of one colour, on somebody with skin of another. */
    void face(MultiBufferSource to, String picture, int tone, int made) {
        smooth(l.face, l.bare);
        float[] sh = SHADE[s.her ? 1 : 0];
        float hot = Mth.clamp(v[Pose.BLUSH], 0, 1) * 0.19f, r = Math.min(1.25f, (tone >> 16 & 255) / (float) (made >> 16 & 255)), g = Math.min(1.25f, (tone >> 8 & 255) / (float) (made >> 8 & 255)), b = Math.min(1.25f, (tone & 255) / (float) (made & 255));
        VertexConsumer t = to.getBuffer(RenderType.entityCutoutNoCull(Painter.folk("hd_" + picture)));
        for (int c : l.face) {
            int i = where[c], o = i * 3;
            float k = hot * s.blush[i];
            corner(t, c, Math.min(1, r * sh[o]), Math.min(1, g * sh[o + 1] * (1 - k)), Math.min(1, b * sh[o + 2] * (1 - 0.8f * k)), 1, 0);
        }
    }

    private void bare(MultiBufferSource to, int tone, int[] hide, float skirt, boolean hands) {
        float[] sh = SHADE[s.her ? 1 : 0];
        float r = (tone >> 16 & 255) / 255f, g = (tone >> 8 & 255) / 255f, b = (tone & 255) / 255f;
        VertexConsumer t = to.getBuffer(RenderType.entityCutoutNoCull(Painter.folk("grain")));
        for (int i = 0; i < l.bareAt.length; i++) {
            int at = l.bareAt[i], limb = at / 12, row = at % 12;
            if (hands ? limb != 1 && limb != 2 || row < 9 : hide != null && hidden(hide[limb], row) || skirt > 0 && limb > 2 && row < skirt - 2) {
                continue;
            }
            for (int e = 0; e < 4; e++) {
                int c = l.bare[i * 4 + e], o = where[c] * 3;
                corner(t, c, r * sh[o], g * sh[o + 1], b * sh[o + 2], 1, 0);
            }
        }
    }

    /** Only hands, for somebody whose arms are drawn with their own skin. */
    void hands(MultiBufferSource to, int tone) {
        smooth(l.face, l.bare);
        bare(to, tone, null, 0, true);
    }

    /** All of them in one colour. */
    void shadow(VertexConsumer to, float r, float g, float b) {
        glow = true;
        smooth(l.face, l.bare);
        for (int[] q : new int[][] { l.face, l.bare }) {
            for (int c : q) {
                corner(to, c, r, g, b, 1, 0);
            }
        }
        smooth(l.cloth);
        for (int c : l.cloth) {
            corner(to, c, r, g, b, 1, 0);
        }
        glow = false;
    }

    /** What can be seen of the skin of somebody who can't see their own face. */
    void arms(MultiBufferSource to, int tone, int[] hide, float skirt) {
        smooth(l.face, l.bare);
        bare(to, tone, hide, skirt, false);
    }

    private static boolean hidden(int rows, int r) {
        return (rows >> r & 1) != 0 && (r == 0 || (rows >> r - 1 & 1) != 0) && (r == 11 || (rows >> r + 1 & 1) != 0);
    }

    private static boolean shows(int rows, int r) {
        return (rows >> r & 1) != 0 || r > 0 && (rows >> r - 1 & 1) != 0 || r < 11 && (rows >> r + 1 & 1) != 0;
    }

    /**
     * What they have on.
     *
     * @param rows  where there's a second layer, if this is that one
     * @param skirt how far down a skirt reaches, or 0: what's under it needn't be drawn
     * @param plain that nothing is worn over the skirt
     */
    void cloth(VertexConsumer to, float fat, boolean second, int[] rows, float skirt, boolean plain, float r, float g, float b, float a) {
        smooth(l.cloth);
        float[] sh = SHADE[s.her ? 1 : 0], at_ = s.her ? thin : uv;
        for (int i = 0; i < l.clothAt.length; i++) {
            int at = l.clothAt[i], limb = at / 12, row = at % 12;
            if (second && rows != null && !shows(rows[limb + 5], row) || skirt > 0 && (limb == 0 && row > 8 && (!second || plain) || limb > 2 && row < skirt - 2)) {
                continue;
            }
            for (int e = 0; e < 4; e++) {
                int c = l.cloth[i * 4 + e], o = where[c] * 3;
                // what's worn over a skirt has to go over its hips as well, and a shirt hangs a little loose
                float k = sh[o], down = limb == 0 ? uv[c * 2 + 1] * 64 - 20 : 0, more = fat + (limb != 0 ? 0 : second && skirt > 0 ? 0.11f * Mth.clamp(down - 5.5f, 0, 4) : 0.05f * Mth.clamp(down - 8, 0, 4));
                if (second) {
                    // the same place on the picture, one layer up
                    float du = limb == 2 ? 16 / 64f : limb == 4 ? -16 / 64f : 0, dv = limb == 0 || limb == 1 || limb == 3 ? 16 / 64f : 0;
                    to.vertex(m, pos[o] + nor[o] * more, pos[o + 1] + nor[o + 1] * more, pos[o + 2] + nor[o + 2] * more).color(r * k, g * k, b * k, a).uv(at_[c * 2] + du, at_[c * 2 + 1] + dv).overlayCoords(over).uv2(light).normal(n, nor[o], nor[o + 1], nor[o + 2]).endVertex();
                } else {
                    to.vertex(m, pos[o] + nor[o] * more, pos[o + 1] + nor[o + 1] * more, pos[o + 2] + nor[o + 2] * more).color(r * k, g * k, b * k, a).uv(at_[c * 2], at_[c * 2 + 1]).overlayCoords(over).uv2(light).normal(n, nor[o], nor[o + 1], nor[o + 2]).endVertex();
                }
            }
        }
    }

    // ------------------------------------------------------------------ eyes, lashes, teeth

    /** Everything on a face that isn't skin. */
    void face(MultiBufferSource to, String iris, int lash) {
        ball(to.getBuffer(RenderType.entityCutoutNoCull(Painter.folk("eye_" + iris))), -1);
        ball(to.getBuffer(RenderType.entityCutoutNoCull(Painter.folk("eye_" + iris))), 1);
        if (lod > 1) {
            return;
        }
        smooth(LAID[0], LAID[1], LAID[2], LAID[3]);
        VertexConsumer t = to.getBuffer(RenderType.entityCutoutNoCull(Painter.folk("face")));
        if (v[Pose.OPEN] > 0.03f || v[Pose.SMILE] > 0.5f || v[Pose.WIDE] > 0.2f) {
            float in = 0.86f + 0.14f * Math.min(1, v[Pose.OPEN] * 1.5f);
            glow = true;
            laid(t, LAID[2], 0.90f * in, 0.86f * in, 0.79f * in, 1);
            glow = false;
            if (lod == 0) {
                laid(t, LAID[3], 0.62f * in, 0.27f * in, 0.28f * in, 1);
            }
        }
        t = to.getBuffer(RenderType.entityTranslucent(Painter.folk("face")));
        if (Mth.clamp(v[Pose.LID], 0, 1) < 0.45f) {
            shine(t, -1);
            shine(t, 1);
        }
        float r = (lash >> 16 & 255) / 255f, g = (lash >> 8 & 255) / 255f, b = (lash & 255) / 255f;
        laid(t, LAID[1], r, g, b, s.her ? 0.62f : 0.30f);
        laid(t, LAID[0], r, g, b, s.her ? 1 : 0.62f);
    }

    private void laid(VertexConsumer to, int[] q, float r, float g, float b, float a) {
        for (int c : q) {
            corner(to, c, r, g, b, a, 0);
        }
    }

    private void ball(VertexConsumer to, int side) {
        Ball k = EYES[lod == 0 ? 0 : 1];
        float yaw = Mth.clamp(-v[Pose.GX], -1.1f, 1.1f) * 27 * Mth.DEG_TO_RAD, pitch = Mth.clamp(v[Pose.GY], -1, 1) * 21 * Mth.DEG_TO_RAD, cy = Mth.cos(yaw), sy = Mth.sin(yaw), cp = Mth.cos(pitch), sp = Mth.sin(pitch);
        float ex = side * s.marks[EYE_X], ey = s.marks[EYE_X + 1], ez = s.marks[EYE_X + 2], rad = s.marks[EYE_R];
        float[] h = M[2];
        float len = (float) Math.sqrt(h[0] * h[0] + h[4] * h[4] + h[8] * h[8]);
        for (int c : k.quads) {
            float x = k.at[c * 3], y = k.at[c * 3 + 1], z = k.at[c * 3 + 2], a = y * cp + z * sp, e = z * cp - y * sp, f = x * cy + e * sy;
            e = e * cy - x * sy;
            // the lids and the lashes keep the light off the top of it
            float s = 1 - 0.42f * Mth.clamp((a - 0.08f) / 0.55f, 0, 1) - 0.16f * Mth.clamp((Math.abs(f) - 0.35f) / 0.5f, 0, 1);
            float px = ex + f * rad, py = ey + a * rad, pz = ez + e * rad;
            to.vertex(m, h[0] * px + h[1] * py + h[2] * pz + h[3], h[4] * px + h[5] * py + h[6] * pz + h[7], h[8] * px + h[9] * py + h[10] * pz + h[11]).color(s, s, s, 1).uv(k.uv[c * 2], k.uv[c * 2 + 1]).overlayCoords(over).uv2(light)
                    .normal(n, (h[0] * f + h[1] * a + h[2] * e) / len, (h[4] * f + h[5] * a + h[6] * e) / len, (h[8] * f + h[9] * a + h[10] * e) / len).endVertex();
        }
    }

    /** A window that's reflected in an eye: it stays where the light is when the eye turns. */
    private void shine(VertexConsumer to, int side) {
        float rad = s.marks[EYE_R], ex = side * s.marks[EYE_X], ey = s.marks[EYE_X + 1], ez = s.marks[EYE_X + 2], gx = Mth.clamp(-v[Pose.GX], -1.1f, 1.1f) * 0.36f, gy = Mth.clamp(v[Pose.GY], -1, 1) * 0.28f;
        spot(to, ex, ey, ez, rad, gx * 0.8f - 0.13f, gy * 0.8f + 0.15f, 0.085f, 0.95f, 192);
        spot(to, ex, ey, ez, rad, gx * 0.8f + 0.15f, gy * 0.8f - 0.17f, 0.11f, 0.26f, 128);
    }

    private void spot(VertexConsumer to, float ex, float ey, float ez, float rad, float x, float y, float big, float a, int u) {
        float[] h = M[2];
        for (int e = 0; e < 4; e++) {
            float dx = x + (e == 0 || e == 1 ? -big : big), dy = y + (e == 0 || e == 3 ? big : -big), z = (float) Math.sqrt(Math.max(0.05f, 1 - dx * dx - dy * dy)) * 1.10f, px = ex + dx * rad * 1.06f, py = ey + dy * rad * 1.06f, pz = ez + z * rad;
            to.vertex(m, h[0] * px + h[1] * py + h[2] * pz + h[3], h[4] * px + h[5] * py + h[6] * pz + h[7], h[8] * px + h[9] * py + h[10] * pz + h[11]).color(1, 1, 1, a).uv((u + 1 + (e > 1 ? 62 : 0)) / 512f, (1 + (e == 0 || e == 3 ? 0 : 62)) / 512f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LIT).normal(n, 0, 1, 0).endVertex();
        }
    }

    private static final int LIT = 0xF000F0;
}
