package com.slowburn.love;

import com.slowburn.net.Net;
import com.slowburn.person.Person;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Two who are close enough that their bodies have to be moved together. */
public final class Duo {
    private static final List<Duo> ALL = new ArrayList<>();
    /** Those who'd rather see it from outside, and need room for a camera. */
    private static final java.util.Set<java.util.UUID> OUTSIDE = new java.util.HashSet<>();
    public final ServerPlayer you;
    public final LivingEntity them;
    public Vec3 at;
    public float yaw, spin;
    public String clip;
    public int age;
    private int idle;
    private boolean over;
    /** Where they'll stand when they get up from a table. */
    private Vec3 back;

    private Duo(ServerPlayer you, LivingEntity them) {
        this.you = you;
        this.them = them;
    }

    public static Duo of(ServerPlayer p) {
        for (Duo d : ALL) {
            if (d.you == p || d.them == p) {
                return d;
            }
        }
        return null;
    }

    public static boolean busy(LivingEntity e) {
        for (Duo d : ALL) {
            if (d.you == e || d.them == e) {
                return true;
            }
        }
        return false;
    }

    public static void watches(ServerPlayer p, boolean outside) {
        if (outside) {
            OUTSIDE.add(p.getUUID());
        } else {
            OUTSIDE.remove(p.getUUID());
        }
    }

    /** Begin, or go on to something else. */
    public static Duo play(ServerPlayer you, LivingEntity them, String clip, float spin) {
        Duo d = of(you);
        boolean dine = clip.startsWith("dine");
        if (dine && (d == null || !d.clip.startsWith("dine"))) {
            BlockPos t = table((ServerLevel) you.level(), you.blockPosition());
            if (t == null) {
                // nowhere to sit down
                return play(you, them, "hands", spin);
            }
            if (d != null) {
                d.end();
            }
            d = new Duo(you, them);
            d.back = you.position().add(them.position()).scale(0.5);
            d.at = new Vec3(t.getX() + 0.5, t.getY(), t.getZ() + 0.5);
            boolean east = chair((ServerLevel) you.level(), t.offset(1, 0, 0));
            float to = east ? 90 : 0;
            Vec3 s = you.position().subtract(them.position());
            d.yaw = s.dot(ahead(to)) < 0 ? to + 180 : to;
            ALL.add(d);
        } else if (d != null && d.back != null && !dine) {
            // up from the table
            Vec3 b = d.back;
            d.end();
            them.moveTo(b.x, b.y, b.z, them.getYRot(), 0);
            d = new Duo(you, them);
            d.place(b);
            ALL.add(d);
        }
        if (d == null || d.them != them) {
            if (d != null) {
                d.end();
            }
            d = new Duo(you, them);
            d.place(you.position().add(them.position()).scale(0.5));
            ALL.add(d);
        }
        d.clip = clip;
        d.spin = spin;
        d.age = 0;
        d.tell();
        return d;
    }

    /** Stand somewhere: as they were, or turned so that there's room to look at them from the side. */
    public void place(Vec3 mid) {
        ServerLevel level = (ServerLevel) this.you.level();
        Vec3 d = this.you.position().subtract(this.them.position());
        float to = d.horizontalDistanceSqr() < 0.01 ? this.you.getYRot() + 180 : (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90;
        // between the two of you, unless there's a table there
        boolean outside = OUTSIDE.contains(this.you.getUUID());
        this.at = new Vec3(mid.x, floor(level, mid), mid.z);
        this.yaw = to;
        double best = -1;
        for (Vec3 m : new Vec3[] { mid, this.them.position(), this.you.position() }) {
            Vec3 on = new Vec3(m.x, floor(level, m), m.z);
            for (int i = 0; i < 12; i++) {
                float turn = to + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * 30;
                Vec3 f = ahead(turn).scale(0.42);
                if (!free(level, on.add(f)) || !free(level, on.subtract(f))) {
                    continue;
                }
                double room = outside ? room(level, on, turn) - ((i + 1) / 2) * 0.12 : 12 - i;
                if (room > best) {
                    best = room;
                    this.at = on;
                    this.yaw = turn;
                }
            }
            if (best >= 0) {
                return;
            }
        }
    }

    /** Turned round to here, unless there's something in the way. */
    void face(float to) {
        Vec3 f = ahead(to).scale(0.42);
        ServerLevel level = (ServerLevel) this.you.level();
        if (free(level, this.at.add(f)) && free(level, this.at.subtract(f))) {
            this.yaw = to;
        }
    }

    /** The nearest table with a chair on both sides of it. */
    private static BlockPos table(ServerLevel level, BlockPos near) {
        BlockPos best = null;
        double least = 99;
        for (BlockPos p : BlockPos.betweenClosed(near.offset(-6, -1, -6), near.offset(6, 1, 6))) {
            double d = p.distSqr(near);
            if (d < least && !chair(level, p) && !level.getBlockState(p).isAir() && (chair(level, p.offset(1, 0, 0)) && chair(level, p.offset(-1, 0, 0)) || chair(level, p.offset(0, 0, -1)) && chair(level, p.offset(0, 0, 1))) && level.getBlockState(p.above(2)).isAir()) {
                least = d;
                best = p.immutable();
            }
        }
        return best;
    }

    private static boolean chair(ServerLevel level, BlockPos p) {
        return level.getBlockState(p).is(net.minecraft.tags.BlockTags.STAIRS) && level.getBlockState(p.above()).isAir();
    }

    /** Whether somebody could stand there. */
    private static boolean free(ServerLevel level, Vec3 v) {
        return level.noCollision(null, new net.minecraft.world.phys.AABB(v.x - 0.27, v.y + 0.05, v.z - 0.27, v.x + 0.27, v.y + 1.75, v.z + 0.27));
    }

    private static double floor(ServerLevel level, Vec3 v) {
        HitResult r = level.clip(new ClipContext(v.add(0, 1.0, 0), v.add(0, -3, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null));
        return r.getType() == HitResult.Type.MISS ? v.y : r.getLocation().y;
    }

    /** How far away a camera could stand on the side that their faces are turned to. */
    private static double room(ServerLevel level, Vec3 at, float yaw) {
        // past their heads on both sides, and lower down, where the furniture is
        Vec3 out = side(yaw).scale(3.6), along = ahead(yaw).scale(0.5);
        double least = 3.6, low = 0;
        for (int i = -1; i <= 1; i++) {
            Vec3 from = at.add(along.x * i, 1.45, along.z * i);
            least = Math.min(least, level.clip(new ClipContext(from, from.add(out), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, null)).getLocation().distanceTo(from));
        }
        Vec3 from = at.add(0, 0.8, 0);
        low = Math.min(3.6, level.clip(new ClipContext(from, from.add(out), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null)).getLocation().distanceTo(from));
        return least + low * 0.4;
    }

    /** Their left, for somebody who looks this way. */
    static Vec3 side(float yaw) {
        float a = yaw * Mth.DEG_TO_RAD;
        return new Vec3(Mth.cos(a), 0, Mth.sin(a));
    }

    static Vec3 ahead(float yaw) {
        float a = yaw * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(a), 0, Mth.cos(a));
    }

    private CompoundTag tag() {
        CompoundTag t = new CompoundTag();
        t.putInt("a", this.them.getId());
        t.putInt("b", this.you.getId());
        t.putString("clip", this.clip);
        t.putDouble("x", this.at.x);
        t.putDouble("y", this.at.y);
        t.putDouble("z", this.at.z);
        t.putFloat("yaw", this.yaw);
        t.putFloat("spin", this.spin);
        return t;
    }

    public void tell() {
        Net.around(this.you, "duo", tag());
    }

    public void end() {
        if (!this.over) {
            this.over = true;
            ALL.remove(this);
            CompoundTag t = new CompoundTag();
            t.putInt("a", this.them.getId());
            t.putInt("b", this.you.getId());
            Net.around(this.you, "duo.end", t);
            if (this.them instanceof Person p) {
                p.held = false;
            }
        }
    }

    public static void tick() {
        for (Duo d : new ArrayList<>(ALL)) {
            d.age++;
            if (d.you.isRemoved() || d.them.isRemoved() || !d.them.isAlive() || !d.you.isAlive() || d.you.level() != d.them.level()) {
                d.end();
                continue;
            }
            if (d.them instanceof Person && Talk.of(d.you) == null) {
                // nobody's holding you for any reason: then nobody should
                if (++d.idle > 40) {
                    d.end();
                    continue;
                }
            } else {
                d.idle = 0;
            }
            d.yaw += d.spin;
            Vec3 f = ahead(d.yaw).scale(0.42);
            boolean own = d.clip.equals("kiss.yours");
            hold(d.them, d.at.subtract(f), d.yaw, false);
            hold(d.you, d.at.add(f), d.yaw + 180, own);
            if (d.them instanceof Person p) {
                p.held = true;
            }
            if (d.age % 60 == 0) {
                // for whoever has only just come close enough to see
                Net.around(d.you, "duo.on", d.tag());
            }
        }
    }

    private static void hold(LivingEntity e, Vec3 at, float yaw, boolean own) {
        e.setDeltaMovement(Vec3.ZERO);
        e.fallDistance = 0;
        if (e.position().distanceToSqr(at) > 0.02) {
            if (e instanceof ServerPlayer p) {
                if (!own) {
                    p.connection.teleport(at.x, at.y, at.z, yaw, 0);
                    return;
                }
                // their hand is busy, and it's telling us things
                p.connection.teleport(at.x, at.y, at.z, 0, 0, java.util.EnumSet.of(net.minecraft.world.entity.RelativeMovement.X_ROT, net.minecraft.world.entity.RelativeMovement.Y_ROT));
            } else {
                e.moveTo(at.x, at.y, at.z, yaw, 0);
            }
        }
        if (!(e instanceof ServerPlayer)) {
            e.setYRot(yaw);
            e.yBodyRot = yaw;
            e.yHeadRot = yaw;
        }
    }

    public static void clear() {
        OUTSIDE.clear();
        ALL.clear();
    }
}
