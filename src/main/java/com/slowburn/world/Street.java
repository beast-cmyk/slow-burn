package com.slowburn.world;

import com.slowburn.Conf;
import com.slowburn.Reg;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Where people walk and cars drive, and how many of them there are at this hour. Places are counted from the middle of the town. */
public final class Street {
    /** A corner that somebody can walk to, and the corners that can be seen from it. */
    static final class Corner {
        final float x, z;
        final boolean city;
        /** Somewhere to stand about. */
        boolean rest;
        final List<Corner> to = new ArrayList<>();

        Corner(float x, float z, boolean city) {
            this.x = x;
            this.z = z;
            this.city = city;
        }
    }

    private static final List<Corner> WALKS = new ArrayList<>();

    private static Corner add(float x, float z, boolean city) {
        Corner c = new Corner(x, z, city);
        WALKS.add(c);
        return c;
    }

    private static Corner rest(float x, float z) {
        Corner c = add(x, z, true);
        c.rest = true;
        return c;
    }

    private static void chain(Corner... c) {
        for (int i = 1; i < c.length; i++) {
            join(c[i - 1], c[i]);
        }
    }

    private static void join(Corner a, Corner b) {
        a.to.add(b);
        b.to.add(a);
    }

    static {
        // the pavements: one ring round every block, and stripes across the road between them
        int w = City.AV.length, h = City.ST.length;
        Corner[][][] at = new Corner[w][h][4];
        for (int i = 0; i < w; i++) {
            for (int j = 0; j < h; j++) {
                float x = City.AV[i], z = City.ST[j];
                for (int k = 0; k < 4; k++) {
                    at[i][j][k] = add(x + ((k & 1) == 0 ? -6.3f : 6.3f) + 0.5f, z + ((k & 2) == 0 ? -6.3f : 6.3f) + 0.5f, true);
                }
                join(at[i][j][0], at[i][j][1]);
                join(at[i][j][2], at[i][j][3]);
                join(at[i][j][0], at[i][j][2]);
                join(at[i][j][1], at[i][j][3]);
            }
        }
        for (int i = 0; i < w; i++) {
            for (int j = 0; j < h; j++) {
                if (i + 1 < w) {
                    join(at[i][j][1], at[i + 1][j][0]);
                    join(at[i][j][3], at[i + 1][j][2]);
                }
                if (j + 1 < h) {
                    // the streets are listed from the south to the north
                    join(at[i][j][0], at[i][j + 1][2]);
                    join(at[i][j][1], at[i][j + 1][3]);
                }
            }
        }
        // the plaza, the fair, the shops and the park, where people don't only walk past
        Corner p1 = add(-16.5f, -98.8f, true), p2 = add(0.5f, -98.8f, true), a1 = rest(-16.5f, -104.5f), a2 = rest(0.5f, -104.5f), a3 = rest(0.5f, -118.5f), a4 = rest(-16.5f, -118.5f), a5 = rest(-8, -106.5f);
        chain(at[1][1][1], p1, p2, at[2][1][0]);
        chain(p1, a1, a4, a3, a2, p2);
        chain(a1, a5, a2);
        Corner f1 = add(-58.5f, -136.8f, true), f2 = add(-44.5f, -136.8f, true), b1 = rest(-58.5f, -143.4f), b2 = rest(-44.5f, -143.4f);
        chain(at[0][2][1], f1, f2, at[1][2][0]);
        chain(f1, b1, b2, f2);
        Corner s1 = add(36.5f, -60.8f, true), c1 = rest(36.5f, -74), c2 = rest(24.5f, -74), c3 = rest(48.5f, -74);
        chain(at[2][0][1], s1, at[3][0][0]);
        chain(s1, c1, c2);
        join(c1, c3);
        Corner k1 = add(-14.5f, -136.8f, true), k2 = rest(-14.5f, -143.5f);
        chain(at[1][2][1], k1, at[2][2][0]);
        join(k1, k2);
        // the old town: round the square, down to the water, along it, and up to the city
        Corner[] ring = new Corner[12];
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6;
            ring[i] = add((float) Math.sin(a) * 11.6f + 0.5f, (float) Math.cos(a) * 11.6f + 0.5f, false);
        }
        for (int i = 0; i < 12; i++) {
            join(ring[i], ring[(i + 1) % 12]);
        }
        Corner sea = add(0.5f, 26.5f, false), west = add(-24.5f, 27, false), east = add(20.5f, 27, false), gate = add(11.4f, -16.5f, false), out = add(11.4f, -46.5f, false), home = add(-29.5f, 5.5f, false);
        join(ring[0], sea);
        join(sea, west);
        join(sea, east);
        join(ring[9], home);
        join(ring[4], gate);
        join(gate, out);
        join(out, at[2][0][2]);
        join(out, at[2][0][3]);
    }

    static Corner near(double x, double z) {
        Corner best = null;
        double least = 1.0E9;
        for (Corner c : WALKS) {
            double d = (c.x - x) * (c.x - x) + (c.z - z) * (c.z - z);
            if (d < least) {
                least = d;
                best = c;
            }
        }
        return best;
    }

    /** As many people and cars as there ought to be, round everybody who's there to see them. */
    public static void tick(ServerLevel level) {
        Town t = Town.of(level);
        if (!t.built || level.getGameTime() % 10 != 0) {
            return;
        }
        RandomSource r = level.random;
        long hour = level.getDayTime() % 24000;
        float busy = hour > 23000 || hour < 1000 ? 0.7f : hour < 13500 ? 1 : hour < 18000 ? 0.8f : 0.35f;
        if (level.isRaining()) {
            busy *= 0.6f;
        }
        for (ServerPlayer p : level.players()) {
            double px = p.getX() - t.middle.getX(), pz = p.getZ() - t.middle.getZ();
            if (!t.covers(p.getX(), p.getZ()) && !t.covers(p.getX() + 30, p.getZ()) && !t.covers(p.getX() - 30, p.getZ()) && !t.covers(p.getX(), p.getZ() - 30)) {
                continue;
            }
            boolean old = pz > City.SOUTH;
            int people = Math.round(Conf.CROWD.get() * busy * (old ? 0.34f : 1));
            AABB round = new AABB(p.blockPosition()).inflate(64, 40, 64);
            int short_ = people - level.getEntitiesOfClass(Passer.class, round).size();
            for (int i = 0; i < Math.min(short_, short_ > people / 2 ? 5 : 1); i++) {
                walker(level, t, px, pz, p, r);
            }
            if (t.city && Conf.CARS.get() > 0) {
                int cars = Math.round(Conf.CARS.get() * Math.max(0.5f, busy));
                List<Car> l = level.getEntitiesOfClass(Car.class, round.inflate(40, 30, 40));
                if (l.stream().filter(c -> c.kind() != Car.TRAIN).count() < cars && pz < City.SOUTH + 40) {
                    car(level, t, px, pz, r);
                }
                if (l.stream().noneMatch(c -> c.kind() == Car.TRAIN) && Math.abs(pz - City.ST[1]) < 90 && r.nextInt(8) == 0) {
                    Car c = Reg.CAR.get().create(level);
                    boolean e = px > (City.WEST + City.EAST) / 2f;
                    c.train(t, e ? 1 : -1);
                    level.addFreshEntity(c);
                }
            }
        }
    }

    private static final String[] LIFTS = { "needle", "wheel" };
    private static final java.util.Map<java.util.UUID, Integer> IN = new java.util.HashMap<>();

    /** Step onto the light, and you're taken up. Or down. */
    public static void lifts(ServerLevel level) {
        Town t = Town.of(level);
        if (!t.city) {
            return;
        }
        for (ServerPlayer p : level.players()) {
            String on = null;
            // it's small, up in the wheel: nobody can walk away from anybody there, so it has to let you down whatever you're doing
            Vec3 car = t.at("lift.wheel.1", null), top = t.at("lift.needle.1", null);
            boolean wheel = car != null && Math.abs(car.x - 1 - p.getX()) < 2.6 && Math.abs(car.z - 1 - p.getZ()) < 2.6 && Math.abs(car.y - p.getY()) < 3, needle = top != null && top.distanceToSqr(p.position()) < 15 * 15 && Math.abs(top.y - p.getY()) < 2;
            boolean busy = com.slowburn.love.Duo.busy(p) || com.slowburn.love.Talk.of(p) != null && !com.slowburn.love.Talk.easy(p);
            if (!busy && (wheel || needle) && (p.tickCount + p.getId()) % 120 == 0) {
                p.displayClientMessage(net.minecraft.network.chat.Component.translatable(wheel ? "slowburn.lift.wheel" : "slowburn.lift.needle"), true);
            }
            if (wheel && p.isShiftKeyDown() && busy && com.slowburn.love.Talk.waits(p)) {
                // that's an answer as well
                com.slowburn.love.Talk.leave(p);
                busy = false;
            }
            if (wheel && p.isShiftKeyDown()) {
                on = "lift.wheel.0";
            }
            for (String l : LIFTS) {
                for (int i = 0; i < 2; i++) {
                    Vec3 a = t.at("lift." + l + "." + i, null);
                    if (a != null && Math.abs(a.x - p.getX()) < 0.62 && Math.abs(a.z - p.getZ()) < 0.62 && Math.abs(a.y - p.getY()) < 1.2) {
                        on = "lift." + l + "." + (1 - i);
                    }
                }
            }
            if (on == null || busy) {
                IN.remove(p.getUUID());
                continue;
            }
            int n = IN.merge(p.getUUID(), 1, Integer::sum);
            boolean up = on.endsWith("1");
            if (n == 14) {
                net.minecraft.nbt.CompoundTag c = new net.minecraft.nbt.CompoundTag();
                c.putString("say", net.minecraft.network.chat.Component.translatable(up ? "slowburn.lift.up" : "slowburn.lift.down").getString());
                com.slowburn.net.Net.to(p, "fade", c);
                level.playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.NOTE_BLOCK_CHIME.value(), net.minecraft.sounds.SoundSource.BLOCKS, 0.7f, up ? 1.2f : 0.8f);
            } else if (n >= 25) {
                IN.remove(p.getUUID());
                Vec3 to = t.at(on + ".out", null);
                Vec3 was = p.position();
                p.teleportTo(level, to.x, to.y, to.z, t.yaw(on + ".out"), 0);
                // whoever was walking with you got in as well
                for (com.slowburn.person.Person w : level.getEntitiesOfClass(com.slowburn.person.Person.class, new AABB(was, was).inflate(8), w -> w.following(p) || w == com.slowburn.love.Talk.with(p) || wheel && w.distanceToSqr(was) < 14)) {
                    w.moveTo(to.x, to.y, to.z, t.yaw(on + ".out"), 0);
                }
            }
        }
    }

    private static void walker(ServerLevel level, Town t, double px, double pz, ServerPlayer p, RandomSource r) {
        for (int k = 0; k < 12; k++) {
            Corner a = WALKS.get(r.nextInt(WALKS.size()));
            if (a.city && !t.city || a.to.isEmpty()) {
                continue;
            }
            Corner b = a.to.get(r.nextInt(a.to.size()));
            if (b.city && !t.city) {
                continue;
            }
            float f = r.nextFloat();
            double x = a.x + (b.x - a.x) * f, z = a.z + (b.z - a.z) * f, d = (x - px) * (x - px) + (z - pz) * (z - pz);
            if (d < (a.city ? 24 * 24 : 15 * 15) || d > 50 * 50) {
                continue;
            }
            Vec3 at = new Vec3(t.middle.getX() + x, t.middle.getY() + 1, t.middle.getZ() + z);
            if (!level.isLoaded(net.minecraft.core.BlockPos.containing(at))) {
                continue;
            }
            Passer w = Reg.PASSER.get().create(level);
            w.begin(a, b, at, r);
            level.addFreshEntity(w);
            return;
        }
    }

    private static void car(ServerLevel level, Town t, double px, double pz, RandomSource r) {
        for (int k = 0; k < 10; k++) {
            int i = r.nextInt(City.AV.length), j = r.nextInt(City.ST.length), way = r.nextInt(4);
            Car c = Reg.CAR.get().create(level);
            if (!c.begin(t, i, j, way, r)) {
                continue;
            }
            double x = c.getX() - t.middle.getX(), z = c.getZ() - t.middle.getZ(), d = (x - px) * (x - px) + (z - pz) * (z - pz);
            if (d < 30 * 30 || d > 92 * 92 || !level.isLoaded(c.blockPosition()) || !level.getEntitiesOfClass(Car.class, c.getBoundingBox().inflate(7)).isEmpty()) {
                continue;
            }
            level.addFreshEntity(c);
            return;
        }
    }

    private Street() {
    }
}
