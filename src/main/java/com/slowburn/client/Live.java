package com.slowburn.client;

import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/** What a face was doing a moment ago, so that it goes from one thing to the next as a face does; and the words that its lips are saying. */
final class Live {
    private static final Map<Integer, Live> ALL = new HashMap<>();
    /** How quickly each part of a face gets where it's going, from the lids to the lower lip. */
    private static final float[] QUICK = { 0.55f, 0.9f, 0.9f, 0.24f, 0.2f, 0.2f, 0.75f, 1, 0.05f, 0.7f, 0.7f, 0.9f, 0.7f, 1, 1, 1, 1 };
    private final float[] f = new float[Pose.N - Pose.LID];
    private float last = -1, began = -1, lookX, lookY, toX, toY, next;
    private String says = "";

    static void forget() {
        ALL.clear();
    }

    private static Live of(int id) {
        if (ALL.size() > 200) {
            ALL.clear();
        }
        return ALL.computeIfAbsent(id, k -> new Live());
    }

    /** They've started to say this. */
    static void says(int id, String s) {
        Live l = of(id);
        l.says = s.toLowerCase(java.util.Locale.ROOT);
        l.began = -2;
    }

    /** Whether they're in the middle of a sentence. */
    static boolean talks(int id) {
        Live l = ALL.get(id);
        return l != null && !l.says.isEmpty();
    }

    private float nod;

    /** Nobody holds still while they talk: the head goes along with the words, and so do the hands, if they're free. */
    static void talk(int id, Pose q, float now, boolean hands) {
        Live l = of(id);
        float want = l.says.isEmpty() ? 0 : 1;
        l.nod += (want - l.nod) * 0.06f;
        float k = l.nod, t = now + id * 7;
        if (k < 0.01f) {
            return;
        }
        float[] v = q.v;
        v[Pose.HB] += k * (1.9f * Mth.sin(t * 0.29f) + 1.3f * Mth.sin(t * 0.47f + 1));
        v[Pose.HT] += k * 2.6f * Mth.sin(t * 0.13f + 2);
        v[Pose.HS] += k * 2.2f * Mth.sin(t * 0.101f);
        v[Pose.TT] += k * 1.2f * Mth.sin(t * 0.083f);
        if (hands) {
            float a = 0.5f + 0.5f * Mth.sin(t * 0.12f), b = 0.5f + 0.5f * Mth.sin(t * 0.091f + 2.2f);
            a *= a;
            b *= b;
            v[Pose.RAF] += k * 16 * a;
            v[Pose.RE] += k * (46 * a + 5 * Mth.sin(t * 0.41f) * a);
            v[Pose.RAT] += k * 14 * a;
            v[Pose.LAF] += k * 13 * b;
            v[Pose.LE] += k * (38 * b + 5 * Mth.sin(t * 0.37f) * b);
            v[Pose.LAT] += k * 12 * b;
        }
    }

    /** Letters for every twentieth of a second. */
    private static final float PACE = 0.82f;

    /** Take the face that this pose asks for, and give back the one that there really is by now. */
    static void face(int id, Pose q, float now) {
        Live l = of(id);
        float[] v = q.v;
        float dt = now - l.last;
        boolean fresh = l.last < 0 || dt < 0 || dt > 30;
        l.last = now;
        l.speak(v, now);
        // eyes are never quite still
        if (now > l.next || fresh) {
            l.next = now + 9 + (float) Math.random() * 46;
            l.toX = ((float) Math.random() - 0.5f) * 0.34f;
            l.toY = ((float) Math.random() - 0.5f) * 0.22f;
        }
        v[Pose.GX] += l.toX;
        v[Pose.GY] += l.toY;
        for (int i = 0; i < l.f.length; i++) {
            int j = Pose.LID + i;
            if (fresh || j == Pose.PUCKER) {
                l.f[i] = v[j];
                continue;
            }
            float quick = j == Pose.LID && v[j] > l.f[i] ? 1.3f : QUICK[i];
            l.f[i] += (v[j] - l.f[i]) * (1 - (float) Math.exp(-quick * dt));
            v[j] = l.f[i];
        }
    }

    private void speak(float[] v, float now) {
        if (this.began == -2) {
            this.began = now;
        }
        if (this.says.isEmpty()) {
            return;
        }
        float at = (now - this.began) * PACE;
        if (this.began < 0 || at < 0 || at >= this.says.length()) {
            if (at >= this.says.length()) {
                this.says = "";
            }
            return;
        }
        int i = (int) at;
        float[] a = shape(this.says.charAt(i)), b = shape(i + 1 < this.says.length() ? this.says.charAt(i + 1) : ' ');
        float t = at - i;
        v[Pose.OPEN] = Math.max(v[Pose.OPEN], Mth.lerp(t, a[0], b[0]));
        v[Pose.WIDE] += Mth.lerp(t, a[1], b[1]);
        v[Pose.ROUND] += Mth.lerp(t, a[2], b[2]);
        v[Pose.PRESS] += Mth.lerp(t, a[3], b[3]);
        v[Pose.TUCK] += Mth.lerp(t, a[4], b[4]);
        // brows go along with what's said
        v[Pose.BROW] += 0.16f * Mth.sin(at * 0.21f) + (this.says.indexOf('?') >= 0 && at > this.says.length() * 0.6f ? 0.45f : 0);
    }

    private static final float[] REST = { 0.02f, 0, 0, 0, 0 }, A = { 0.62f, 0.25f, 0, 0, 0 }, E = { 0.38f, 0.55f, 0, 0, 0 }, I = { 0.24f, 0.8f, 0, 0, 0 }, O = { 0.5f, 0, 0.62f, 0, 0 }, U = { 0.2f, 0, 0.95f, 0, 0 }, M = { 0, 0, 0, 1, 0 }, F = { 0.10f, 0.2f, 0, 0, 1 }, S = { 0.13f, 0.5f, 0, 0, 0 },
            L = { 0.27f, 0.25f, 0, 0, 0 }, STOP = { 0, 0, 0, 0.35f, 0 };

    /** What a mouth looks like at the sound of a letter. */
    private static float[] shape(char c) {
        return switch (c) {
            case 'a', 'h' -> A;
            case 'e' -> E;
            case 'i', 'y' -> I;
            case 'o' -> O;
            case 'u', 'w', 'q' -> U;
            case 'm', 'b', 'p' -> M;
            case 'f', 'v' -> F;
            case 's', 'z', 'c', 'x', 'j' -> S;
            case '.', ',', '?', '!', ':', ';' -> STOP;
            case ' ', '\'', '"', '-' -> REST;
            default -> L;
        };
    }

    /** How far lips have parted, from 0 to 1. One closes over the other, softly, and lets go; and then it's the other's turn. */
    static float parts(float t, boolean first) {
        return 0.5f + 0.5f * Mth.sin(t * 0.125f + 1.2f * Mth.sin(t * 0.037f) + (first ? 0 : Mth.PI));
    }

    /** Two mouths that have found each other: they press, soften, part a little and close again, and never both at once. */
    static void kiss(Pose q, float t, boolean first) {
        float much = Mth.clamp((q.v[Pose.PUCKER] - 0.35f) / 0.5f, 0, 1);
        if (much <= 0) {
            return;
        }
        float p = t * 0.125f + 1.2f * Mth.sin(t * 0.037f) + (first ? 0 : Mth.PI), w = parts(t, first), slow = 0.5f + 0.5f * Mth.sin(t * 0.061f + (first ? 1 : 0));
        q.v[Pose.OPEN] += much * 0.44f * w * w * (0.45f + 0.55f * slow);
        q.v[Pose.PRESS] += much * 0.62f * (1 - w) * (1 - w);
        q.v[Pose.TUCK] += much * 0.45f * Math.max(0, Mth.sin(p + 1.9f)) * slow;
        q.v[Pose.WIDE] += much * 0.22f * Mth.sin(p * 0.5f);
        // lips are put forward and drawn in again, never quite the same way twice
        q.v[Pose.PUCKER] = Mth.clamp(q.v[Pose.PUCKER] - much * 0.26f * w * (0.4f + 0.6f * slow), 0, 1);
        q.v[Pose.BROW] += much * (0.22f + 0.25f * slow);
        q.v[Pose.FROWN] -= much * 0.42f * slow;
    }

    /** Turn the eyes to something that's here in the space of their own head, as far as eyes go. */
    static void look(Pose q, Matrix4f head, Vector3f at, float much) {
        Vector3f p = head.invertAffine(new Matrix4f()).transformPosition(new Vector3f(at)).sub(0, 4, 2);
        if (p.z < 0.5f) {
            return;
        }
        float yaw = (float) Math.toDegrees(Mth.atan2(p.x, p.z)), pitch = (float) Math.toDegrees(Mth.atan2(p.y, Math.sqrt(p.x * p.x + p.z * p.z)));
        if (Math.abs(yaw) > 62) {
            return;
        }
        q.v[Pose.GX] = Mth.lerp(much, q.v[Pose.GX], Mth.clamp(-yaw / 30, -1.1f, 1.1f));
        q.v[Pose.GY] = Mth.lerp(much, q.v[Pose.GY], Mth.clamp(pitch / 26, -1.1f, 1.1f));
    }

    private Live() {
    }
}
