package com.slowburn.client;

import com.slowburn.SlowBurn;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.io.DataInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * Somebody who can't be walked through: for any place near them, how far it is to their skin, and which way is out. Each part of a body
 * was measured once, and is carried along with the bones. All of it is counted in the space that two people share, where the first of
 * them looks along +z, and in the same sixteenths for both.
 */
final class Solid {
    static final int BELLY = 1, CHEST = 2, HEAD = 4, ARMS = 8 | 16, FORE = 32 | 64, LEGS = 128 | 256 | 512 | 1024, BODY = BELLY | CHEST, ALL = 2047;

    private record Grid(float h, float x, float y, float z, int nx, int ny, int nz, byte[] d) {
    }

    private static Map<String, Grid[]> people;

    static void forget() {
        people = null;
    }

    private static synchronized Map<String, Grid[]> load() {
        if (people == null) {
            Map<String, Grid[]> m = new HashMap<>();
            try (DataInputStream in = new DataInputStream(new java.util.zip.GZIPInputStream(Minecraft.getInstance().getResourceManager().open(new ResourceLocation(SlowBurn.ID, "folk.solid")), 65536))) {
                int n = in.readUnsignedByte();
                for (int i = 0; i < n; i++) {
                    String id = in.readUTF();
                    Grid[] g = new Grid[11];
                    int parts = in.readUnsignedByte();
                    for (int k = 0; k < parts; k++) {
                        int p = in.readUnsignedByte();
                        float h = in.readFloat(), x = in.readFloat();
                        int nx = in.readUnsignedByte();
                        float y = in.readFloat();
                        int ny = in.readUnsignedByte();
                        float z = in.readFloat();
                        int nz = in.readUnsignedByte();
                        byte[] d = new byte[nx * ny * nz];
                        in.readFully(d);
                        g[p] = new Grid(h, x, y, z, nx, ny, nz, d);
                        if (p > 2) {
                            // the left one is the same, in a mirror
                            g[p + 1] = g[p];
                        }
                    }
                    m.put(id, g);
                }
            } catch (IOException | RuntimeException e) {
                SlowBurn.LOG.error("Nobody is solid", e);
            }
            people = m;
        }
        return people;
    }

    final Doll d;
    final float size;
    final boolean turned;
    private final Grid[] grid;
    private final float[][] back = new float[11][12];
    private final float[] scale = new float[11];

    Solid(Doll d, float size, boolean turned) {
        this.d = d;
        this.size = size;
        this.turned = turned;
        this.grid = load().get(d.who);
        again();
    }

    boolean there() {
        return grid != null;
    }

    private Matrix4f bone(int p) {
        return p == 0 ? d.belly : p == 1 ? d.chest : p == 2 ? d.head : p < 5 ? d.upper[p - 3] : p < 7 ? d.lower[p - 5] : p < 9 ? d.upper[p - 5] : d.lower[p - 7];
    }

    /** They've moved. */
    void again() {
        for (int p = 0; p < 11; p++) {
            again(p);
        }
    }

    private void again(int p) {
        Matrix4f m = bone(p), i = m.invertAffine(new Matrix4f());
        float[] o = back[p];
        float s = 1 / size, t = turned ? -s : s;
        o[0] = i.m00() * t;
        o[1] = i.m10() * s;
        o[2] = i.m20() * t;
        o[3] = i.m30();
        o[4] = i.m01() * t;
        o[5] = i.m11() * s;
        o[6] = i.m21() * t;
        o[7] = i.m31();
        o[8] = i.m02() * t;
        o[9] = i.m12() * s;
        o[10] = i.m22() * t;
        o[11] = i.m32();
        scale[p] = size * (float) Math.sqrt(m.m00() * m.m00() + m.m01() * m.m01() + m.m02() * m.m02());
    }

    /** Only an arm has. */
    void arm(int h) {
        again(3 + h);
        again(5 + h);
    }

    Vector3f share(Vector3f p) {
        return turned ? p.set(-p.x * size, p.y * size, -p.z * size) : p.mul(size);
    }

    Vector3f shareWay(Vector3f p) {
        return turned ? p.set(-p.x, p.y, -p.z) : p;
    }

    /** Out of the space that's shared, to where their own feet are. */
    Vector3f own(Vector3f p) {
        return turned ? p.set(-p.x / size, p.y / size, -p.z / size) : p.div(size);
    }

    /** The way out at the last place that was asked for. */
    float nx, ny, nz;
    int part;

    /** How far it is from here to their skin, if it's near; less than nothing inside. */
    float far(float x, float y, float z, int which) {
        float best = 9;
        for (int p = 0; p < 11; p++) {
            if ((which >> p & 1) == 0) {
                continue;
            }
            Grid g = grid[p];
            if (g == null) {
                continue;
            }
            float[] m = back[p];
            float a = m[0] * x + m[1] * y + m[2] * z + m[3], b = m[4] * x + m[5] * y + m[6] * z + m[7], c = m[8] * x + m[9] * y + m[10] * z + m[11];
            boolean left = p > 2 && (p & 1) == 0;
            a = ((left ? -a : a) - g.x) / g.h;
            b = (b - g.y) / g.h;
            c = (c - g.z) / g.h;
            if (a < 0 || b < 0 || c < 0 || a >= g.nx - 1 || b >= g.ny - 1 || c >= g.nz - 1) {
                continue;
            }
            int i = (int) a, j = (int) b, k = (int) c, o = (k * g.ny + j) * g.nx + i, ny_ = g.nx, nz_ = g.nx * g.ny;
            a -= i;
            b -= j;
            c -= k;
            byte[] d = g.d;
            float v000 = d[o], v100 = d[o + 1], v010 = d[o + ny_], v110 = d[o + ny_ + 1], v001 = d[o + nz_], v101 = d[o + nz_ + 1], v011 = d[o + nz_ + ny_], v111 = d[o + nz_ + ny_ + 1];
            float x00 = v000 + (v100 - v000) * a, x10 = v010 + (v110 - v010) * a, x01 = v001 + (v101 - v001) * a, x11 = v011 + (v111 - v011) * a, y0 = x00 + (x10 - x00) * b, y1 = x01 + (x11 - x01) * b, v = (y0 + (y1 - y0) * c) / 32 * scale[p];
            if (v < best) {
                best = v;
                part = p;
                float gx = ((v100 - v000) * (1 - b) + (v110 - v010) * b) * (1 - c) + ((v101 - v001) * (1 - b) + (v111 - v011) * b) * c, gy = (x10 - x00) * (1 - c) + (x11 - x01) * c, gz = y1 - y0;
                gx = left ? -gx : gx;
                float ax = m[0] * gx + m[4] * gy + m[8] * gz, ay = m[1] * gx + m[5] * gy + m[9] * gz, az = m[2] * gx + m[6] * gy + m[10] * gz, l = (float) Math.sqrt(ax * ax + ay * ay + az * az);
                l = l < 1.0E-9f ? 1 : l;
                nx = ax / l;
                ny = ay / l;
                nz = az / l;
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ heads

    /** How deep a head is in somebody, leaving out the lips if they're meant to be there; and which way is out, in n. */
    float head(Solid you, boolean kissing, int which, float[] n) {
        float[] p = Flesh.dots(d.who);
        float mouth = Flesh.mouth(d.who, 0).y, deep = 0, x = 0, y = 0, z = 0;
        for (int i = 0; i < p.length; i += 3) {
            if (kissing && (p[i + 2] < 0.5f || Math.abs(p[i]) < 1.35f && p[i + 1] > mouth - 0.95f && p[i + 1] < mouth + 0.72f)) {
                continue;
            }
            Vector3f v = share(d.head.transformPosition(new Vector3f(p[i], p[i + 1], p[i + 2])));
            float in = -you.far(v.x, v.y, v.z, which);
            if (in > deep) {
                deep = in;
                x = you.nx;
                y = you.ny;
                z = you.nz;
            }
        }
        if (n != null) {
            n[0] = x;
            n[1] = y;
            n[2] = z;
        }
        return deep;
    }

    // ------------------------------------------------------------------ hands

    /** What a hand is made of, for whatever might run into it: rods with round ends, from here to there and so thick. Palm first, then finger by finger. */
    float[][] rods(int h, float[][] s) {
        Hand k = Hand.of(d.who);
        float[][] o = new float[19][];
        for (int f = 0; f < 4; f++) {
            Vector3f j = k.joint[f][0];
            o[f] = rod(h, new Vector3f(k.mid * 0.7f, -4.55f, j.z * 0.62f), new Vector3f(k.mid + 0.06f, j.y + 0.12f, j.z), k.half * 0.9f);
        }
        for (int f = 0; f < 5; f++) {
            Vector3f[] j = k.joints(f, s[f]);
            for (int i = 0; i < 3; i++) {
                o[4 + f * 3 + i] = rod(h, j[i], j[i + 1], k.thick[f][i]);
            }
        }
        return o;
    }

    private float[] rod(int h, Vector3f a, Vector3f b, float r) {
        a = share(Hand.put(d, h, a));
        b = share(Hand.put(d, h, b));
        return new float[] { a.x, a.y, a.z, b.x, b.y, b.z, r * size };
    }

    /** How far this is from a rod, and which way is out of it. */
    static float from(float[] r, float x, float y, float z, float[] n) {
        float ax = r[3] - r[0], ay = r[4] - r[1], az = r[5] - r[2], px = x - r[0], py = y - r[1], pz = z - r[2], t = Mth.clamp((px * ax + py * ay + pz * az) / Math.max(1.0E-9f, ax * ax + ay * ay + az * az), 0, 1);
        px -= ax * t;
        py -= ay * t;
        pz -= az * t;
        float l = (float) Math.sqrt(px * px + py * py + pz * pz);
        if (n != null) {
            float k = l < 1.0E-6f ? 0 : 1 / l;
            n[0] = px * k;
            n[1] = py * k;
            n[2] = pz * k;
        }
        return l - r[6];
    }

    /** How near two rods come to each other, between their skins. */
    static float between(float[] a, float[] b) {
        float ux = a[3] - a[0], uy = a[4] - a[1], uz = a[5] - a[2], vx = b[3] - b[0], vy = b[4] - b[1], vz = b[5] - b[2], wx = a[0] - b[0], wy = a[1] - b[1], wz = a[2] - b[2];
        float aa = ux * ux + uy * uy + uz * uz, bb = ux * vx + uy * vy + uz * vz, cc = vx * vx + vy * vy + vz * vz, dd = ux * wx + uy * wy + uz * wz, ee = vx * wx + vy * wy + vz * wz, den = aa * cc - bb * bb;
        float s = den < 1.0E-7f ? 0 : Mth.clamp((bb * ee - cc * dd) / den, 0, 1), t = cc < 1.0E-9f ? 0 : Mth.clamp((bb * s + ee) / cc, 0, 1);
        s = aa < 1.0E-9f ? 0 : Mth.clamp((bb * t - dd) / aa, 0, 1);
        float x = wx + ux * s - vx * t, y = wy + uy * s - vy * t, z = wz + uz * s - vz * t;
        return (float) Math.sqrt(x * x + y * y + z * z) - a[6] - b[6];
    }
}
