package com.slowburn.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.slowburn.SlowBurn;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/** Hair for when you're close to it: the same styles as the small blocks, but smooth, and combed into strands. */
final class Locks {
    private static Map<String, Locks> all;
    private final float[] at, turned, uv;
    private final int[] tint;
    private final int[] piece;

    private Locks(DataInputStream in) throws IOException {
        int n = in.readInt(), q = in.readInt();
        this.at = new float[n * 3];
        this.turned = new float[n * 3];
        this.uv = new float[n * 2];
        this.tint = new int[n];
        this.piece = new int[q * 4];
        for (int i = 0; i < n * 3; i++) {
            this.at[i] = in.readShort() / 512f;
        }
        for (int i = 0; i < n * 3; i++) {
            this.turned[i] = in.readByte() / 127f;
        }
        for (int i = 0; i < n; i++) {
            this.tint[i] = in.readUnsignedByte() << 16 | in.readUnsignedByte() << 8 | in.readUnsignedByte();
        }
        for (int i = 0; i < n * 2; i++) {
            this.uv[i] = in.readShort() / 1024f;
        }
        for (int i = 0; i < q * 4; i++) {
            this.piece[i] = in.readUnsignedShort();
        }
    }

    static void forget() {
        all = null;
    }

    static Locks get(String name) {
        if (all == null) {
            all = new HashMap<>();
            try (DataInputStream in = new DataInputStream(new BufferedInputStream(Minecraft.getInstance().getResourceManager().open(new ResourceLocation(SlowBurn.ID, "folk.hair"))))) {
                int n = in.readInt();
                for (int i = 0; i < n; i++) {
                    byte[] b = new byte[in.readByte()];
                    in.readFully(b);
                    all.put(new String(b, java.nio.charset.StandardCharsets.US_ASCII), new Locks(in));
                }
            } catch (IOException e) {
                SlowBurn.LOG.error("Nobody's hair could be combed", e);
            }
        }
        return all.get(name);
    }

    /** Hands that are in it: where, which way they're going, how wide, and how firmly they hold on. In the space of the head. */
    static float[][] combs;

    /** Where a strand has gone because of a hand. */
    private static void comb(float[][] by, float[] at, int i, float[] o) {
        float x = at[i], y = at[i + 1], z = at[i + 2];
        o[0] = x;
        o[1] = y;
        o[2] = z;
        for (float[] c : by) {
            float a = x - c[0], b = y - c[1], d = z - c[2], r = c[6], k = (float) Math.exp(-(a * a + b * b + d * d) / (r * r)), h = k * c[7];
            o[0] += k * c[3] - h * a;
            o[1] += k * c[4] - h * b;
            o[2] += k * c[5] - h * d;
        }
    }

    /** Draw it here, in sixteenths. The colour is laid over its own. */
    void draw(PoseStack p, VertexConsumer to, int light, int over, float[][] by) {
        float[] q = new float[3];
        Matrix4f m = p.last().pose();
        Matrix3f k = p.last().normal();
        float or = (over >> 16 & 255) / 65025f, og = (over >> 8 & 255) / 65025f, ob = (over & 255) / 65025f;
        for (int o : this.piece) {
            int c = this.tint[o], i = o * 3;
            if (by == null) {
                q[0] = this.at[i];
                q[1] = this.at[i + 1];
                q[2] = this.at[i + 2];
            } else {
                comb(by, this.at, i, q);
            }
            to.vertex(m, q[0], q[1], q[2]).color((c >> 16 & 255) * or, (c >> 8 & 255) * og, (c & 255) * ob, 1).uv(this.uv[o * 2], this.uv[o * 2 + 1]).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(k, this.turned[i], this.turned[i + 1], this.turned[i + 2]).endVertex();
        }
    }
}
