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

/** Hair, glasses and jewels, made of small blocks half the size of a skin's pixels. */
public final class Vox {
    private static final float[][] N = { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 }, { 0, 0, -1 } };
    private static Map<String, Vox> all;
    private final byte[] box;
    private final int[] tint;

    private Vox(DataInputStream in) throws IOException {
        int n = in.readInt();
        this.box = new byte[n * 7];
        this.tint = new int[n];
        for (int i = 0; i < n; i++) {
            in.readFully(this.box, i * 7, 7);
            this.tint[i] = in.readInt();
        }
    }

    public static void forget() {
        all = null;
    }

    public static Vox get(String name) {
        if (all == null) {
            all = new HashMap<>();
            try (DataInputStream in = new DataInputStream(new BufferedInputStream(Minecraft.getInstance().getResourceManager().open(new ResourceLocation(SlowBurn.ID, "folk.vox"))))) {
                int n = in.readInt();
                for (int i = 0; i < n; i++) {
                    byte[] b = new byte[in.readByte()];
                    in.readFully(b);
                    all.put(new String(b, java.nio.charset.StandardCharsets.US_ASCII), new Vox(in));
                }
            } catch (IOException e) {
                SlowBurn.LOG.error("Nobody's hair could be read", e);
            }
        }
        return all.get(name);
    }

    /** Draw it here, in sixteenths. The colour is laid over its own. */
    public void draw(PoseStack p, VertexConsumer to, int light, int over) {
        Matrix4f m = p.last().pose();
        Matrix3f k = p.last().normal();
        float or = (over >> 16 & 255) / 255f, og = (over >> 8 & 255) / 255f, ob = (over & 255) / 255f;
        for (int i = 0; i < this.tint.length; i++) {
            int o = i * 7, f = this.box[o];
            float x0 = this.box[o + 1] * 0.5f, y0 = this.box[o + 2] * 0.5f, z0 = this.box[o + 3] * 0.5f, x1 = this.box[o + 4] * 0.5f, y1 = this.box[o + 5] * 0.5f, z1 = this.box[o + 6] * 0.5f;
            int c = this.tint[i];
            float r = (c >> 16 & 255) / 255f * or, g = (c >> 8 & 255) / 255f * og, b = (c & 255) / 255f * ob;
            float[] n = N[f];
            if (f < 2) {
                quad(m, k, to, light, r, g, b, n, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1);
            } else if (f < 4) {
                quad(m, k, to, light, r, g, b, n, x0, y0, z0, x0, y0, z1, x1, y0, z1, x1, y0, z0);
            } else {
                quad(m, k, to, light, r, g, b, n, x0, y1, z0, x0, y0, z0, x1, y0, z0, x1, y1, z0);
            }
        }
    }

    static void quad(Matrix4f m, Matrix3f k, VertexConsumer to, int light, float r, float g, float b, float[] n, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz) {
        to.vertex(m, ax, ay, az).color(r, g, b, 1).uv(0.2f, 0.2f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(k, n[0], n[1], n[2]).endVertex();
        to.vertex(m, bx, by, bz).color(r, g, b, 1).uv(0.2f, 0.8f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(k, n[0], n[1], n[2]).endVertex();
        to.vertex(m, cx, cy, cz).color(r, g, b, 1).uv(0.8f, 0.8f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(k, n[0], n[1], n[2]).endVertex();
        to.vertex(m, dx, dy, dz).color(r, g, b, 1).uv(0.8f, 0.2f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(k, n[0], n[1], n[2]).endVertex();
    }
}
