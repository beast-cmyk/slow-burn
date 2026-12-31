package com.slowburn.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.slowburn.world.Car;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Cars, vans, buses and the train, out of a few shapes each. They look along +z, and stand on y = 0, in sixteenths. */
public final class CarRenderer extends EntityRenderer<Car> {
    private Matrix4f m;
    private Matrix3f n;
    private VertexConsumer to;
    private int light;

    CarRenderer(EntityRendererProvider.Context c) {
        super(c);
        this.shadowRadius = 1.1f;
    }

    @Override
    public ResourceLocation getTextureLocation(Car c) {
        return Painter.folk("white");
    }

    private static int dark(int c, float k) {
        return (int) Math.min(255, (c >> 16 & 255) * k) << 16 | (int) Math.min(255, (c >> 8 & 255) * k) << 8 | (int) Math.min(255, (c & 255) * k);
    }

    /** A block whose top can be shorter and narrower than its foot: f and b are how far the front and the back lean in, s the sides. */
    private void box(float x0, float y0, float z0, float x1, float y1, float z1, float f, float b, float s, int c) {
        float r = (c >> 16 & 255) / 255f, g = (c >> 8 & 255) / 255f, l = (c & 255) / 255f;
        float h = y1 - y0, u = Mth.sqrt(h * h + f * f), w = Mth.sqrt(h * h + b * b), v = Mth.sqrt(h * h + s * s);
        Vox.quad(this.m, this.n, this.to, this.light, r, g, l, new float[] { 0, f / u, h / u }, x0 + s, y1, z1 - f, x0, y0, z1, x1, y0, z1, x1 - s, y1, z1 - f);
        Vox.quad(this.m, this.n, this.to, this.light, r, g, l, new float[] { 0, b / w, -h / w }, x1 - s, y1, z0 + b, x1, y0, z0, x0, y0, z0, x0 + s, y1, z0 + b);
        Vox.quad(this.m, this.n, this.to, this.light, r, g, l, new float[] { -h / v, s / v, 0 }, x0 + s, y1, z0 + b, x0, y0, z0, x0, y0, z1, x0 + s, y1, z1 - f);
        Vox.quad(this.m, this.n, this.to, this.light, r, g, l, new float[] { h / v, s / v, 0 }, x1 - s, y1, z1 - f, x1, y0, z1, x1, y0, z0, x1 - s, y1, z0 + b);
        Vox.quad(this.m, this.n, this.to, this.light, r, g, l, new float[] { 0, 1, 0 }, x0 + s, y1, z0 + b, x0 + s, y1, z1 - f, x1 - s, y1, z1 - f, x1 - s, y1, z0 + b);
        Vox.quad(this.m, this.n, this.to, this.light, r * 0.4f, g * 0.4f, l * 0.4f, new float[] { 0, -1, 0 }, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1);
    }

    private void wheel(PoseStack p, float x, float z, float r, float w, float roll) {
        p.pushPose();
        p.translate(x, r, z);
        p.mulPose(Axis.XP.rotation(roll));
        Matrix4f was = this.m;
        Matrix3f wasN = this.n;
        this.m = p.last().pose();
        this.n = p.last().normal();
        int k = 10;
        for (int i = 0; i < k; i++) {
            float a = Mth.TWO_PI * i / k, b = Mth.TWO_PI * (i + 1) / k, ya = Mth.cos(a), za = Mth.sin(a), yb = Mth.cos(b), zb = Mth.sin(b);
            Vox.quad(this.m, this.n, this.to, this.light, 0.09f, 0.09f, 0.10f, new float[] { 0, (ya + yb) / 2, (za + zb) / 2 }, -w, ya * r, za * r, w, ya * r, za * r, w, yb * r, zb * r, -w, yb * r, zb * r);
            for (int s = -1; s <= 1; s += 2) {
                float o = s * w, in = 0.58f;
                Vox.quad(this.m, this.n, this.to, this.light, 0.10f, 0.10f, 0.11f, new float[] { s, 0, 0 }, o, ya * r, za * r, o, ya * r * in, za * r * in, o, yb * r * in, zb * r * in, o, yb * r, zb * r);
                float c = i % 2 == 0 ? 0.74f : 0.45f;
                Vox.quad(this.m, this.n, this.to, this.light, c, c, c + 0.03f, new float[] { s, 0, 0 }, o, 0, 0, o, ya * r * in, za * r * in, o, yb * r * in, zb * r * in, o, 0, 0);
            }
        }
        this.m = was;
        this.n = wasN;
        p.popPose();
    }

    @Override
    public void render(Car e, float yaw, float pt, PoseStack p, MultiBufferSource buf, int l) {
        p.pushPose();
        p.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(pt, e.yRotO, e.getYRot())));
        p.scale(1 / 16f, 1 / 16f, 1 / 16f);
        this.m = p.last().pose();
        this.n = p.last().normal();
        this.light = l;
        this.to = buf.getBuffer(RenderType.entityCutoutNoCull(Painter.folk("white")));
        int c = e.colour(), glass = 0x1E2A36, trim = 0x23252B;
        float roll = Mth.lerp(pt, e.rollO, e.roll);
        long t = e.level().getDayTime() % 24000;
        boolean night = t > 12600 && t < 23400 || e.level().isRaining();
        switch (e.kind()) {
            case Car.VAN -> {
                box(-15, 6, -40, 15, 18, 40, 0, 0, 0, c);
                box(-15, 18, -40, 15, 38, 24, 0, 0, 1.5f, c);
                box(-14.6f, 18, 22, 14.6f, 36, 38, 13, 0, 2, glass);
                box(-15.2f, 24, 8, 15.2f, 34, 18, 0, 0, 1.4f, glass);
                box(-15.4f, 13, -38, 15.4f, 15, 20, 0, 0, 0, dark(c, 0.6f));
                lamps(15, 11, 40, -40, night, buf);
                wheels(p, 13, 26, -26, 7, roll);
            }
            case Car.BUS -> {
                box(-19, 6, -68, 19, 50, 68, 2, 1, 1.5f, c);
                box(-19.3f, 26, -64, 19.3f, 42, 62, 0, 0, 0.6f, glass);
                box(-17, 20, 66, 17, 44, 68.6f, 1, 0, 0, glass);
                for (int i = -52; i <= 50; i += 17) {
                    box(-19.5f, 25, i, 19.5f, 43, i + 2, 0, 0, 0.6f, c);
                }
                box(-19.4f, 13, -67, 19.4f, 16, 67, 0, 0, 0, 0xF0EDE6);
                box(-14, 50, -30, 14, 54, 10, 3, 3, 2, 0xD8D8DA);
                glow(buf);
                box(-12, 45, 67.2f, 12, 49, 67.8f, 0, 0, 0, 0xFFC24A);
                solid(buf, l);
                lamps(19, 12, 68, -68, night, buf);
                wheels(p, 16, 44, -42, 8.5f, roll);
            }
            case Car.TRAIN -> {
                for (int k = -1; k <= 1; k++) {
                    float z = k * 118;
                    box(-18, 3, z - 56, 18, 44, z + 56, k == 1 ? 14 : 0, k == -1 ? 14 : 0, 3, c);
                    box(-18.2f, 9, z - 55, 18.2f, 13, z + 55, 0, 0, 0, 0xD8406A);
                    if (night) {
                        glow(buf);
                    }
                    box(-18.1f, 22, z - 48, 18.1f, 36, z + 48, 0, 0, 1.2f, night ? 0xFFE8B8 : glass);
                    solid(buf, l);
                    for (int i = -40; i <= 40; i += 16) {
                        box(-18.4f, 21, z + i - 1.5f, 18.4f, 37, z + i + 1.5f, 0, 0, 1.2f, c);
                    }
                }
                glow(buf);
                for (int s = -1; s <= 1; s += 2) {
                    box(s * 10 - 3, 12, 173.6f, s * 10 + 3, 16, 174.8f, 0, 0, 0, 0xFFF6DC);
                    box(s * 10 - 3, 12, -174.8f, s * 10 + 3, 16, -173.6f, 0, 0, 0, 0xFF3A30);
                }
                solid(buf, l);
            }
            default -> {
                boolean taxi = e.kind() == Car.TAXI;
                box(-14, 5, -31, 14, 14, 32, 1.5f, 1, 0, c);
                box(-14, 14, -31, 14, 17.5f, 31, 5, 2, 1, dark(c, 1.06f));
                box(-13, 17, -24, 13, 28, 15, 10, 7, 3, glass);
                box(-10.2f, 27.2f, -17.4f, 10.2f, 29, 5.4f, 1, 1, 0.8f, c);
                for (int s = -1; s <= 1; s += 2) {
                    box(s * 12 - 1.3f, 17, -7, s * 12 + 1.3f, 27.6f, -4.6f, 0, 0, 0, c);
                    box(s * 15 - 1.6f, 17.5f, 9.5f, s * 15 + 1.6f, 20.5f, 12, 0, 0, 0, dark(c, 0.8f));
                }
                box(-14.3f, 6, -30, 14.3f, 7.4f, 30, 0, 0, 0, trim);
                box(-12, 7, 31.2f, 12, 9.6f, 32.6f, 0, 0, 0, trim);
                if (taxi) {
                    for (int i = -20; i < 24; i += 4) {
                        box(-14.25f, 11 + (i / 4 & 1) * 1.2f, i, 14.25f, 12.2f + (i / 4 & 1) * 1.2f, i + 4, 0, 0, 0, trim);
                    }
                    glow(buf);
                    box(-5, 29, -8, 5, 32, -4, 0.6f, 0.6f, 0.6f, 0xFFF0B8);
                    solid(buf, l);
                }
                lamps(14, 10.5f, 31.6f, -31, night, buf);
                wheels(p, 12.4f, 20, -19.5f, 6, roll);
            }
        }
        p.popPose();
        super.render(e, yaw, pt, p, buf, l);
    }

    private void glow(MultiBufferSource buf) {
        this.light = LightTexture.FULL_BRIGHT;
    }

    private void solid(MultiBufferSource buf, int l) {
        this.light = l;
    }

    private void lamps(float x, float y, float front, float back, boolean night, MultiBufferSource buf) {
        int was = this.light;
        if (night) {
            glow(buf);
        }
        for (int s = -1; s <= 1; s += 2) {
            float a = s * (x - 4);
            box(a - 3, y, front - 1, a + 3, y + 3, front + 0.7f, 0, 0, 0, night ? 0xFFF8E0 : 0xDCE2E6);
            box(a - 3, y, back - 0.7f, a + 3, y + 3, back + 1, 0, 0, 0, night ? 0xFF3A30 : 0x9A2A2A);
        }
        this.light = was;
    }

    private void wheels(PoseStack p, float x, float front, float back, float r, float roll) {
        for (int s = -1; s <= 1; s += 2) {
            wheel(p, s * x, front, r, 2.4f, roll);
            wheel(p, s * x, back, r, 2.4f, roll);
        }
    }

    @Override
    public boolean shouldRender(Car e, net.minecraft.client.renderer.culling.Frustum f, double x, double y, double z) {
        float w = Car.length(e.kind()) / 2 + 1;
        return e.shouldRender(x, y, z) && f.isVisible(e.getBoundingBox().inflate(w, 2, w));
    }
}
