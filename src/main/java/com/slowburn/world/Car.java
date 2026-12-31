package com.slowburn.world;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/** A car, a taxi, a van or a bus, going round the city on the right-hand side of the road and stopping for people. Or the train over the second street. */
public class Car extends Entity {
    public static final int CAR = 0, TAXI = 1, VAN = 2, BUS = 3, TRAIN = 4;
    private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(Car.class, EntityDataSerializers.INT);
    // from which crossing to which, and which way that is: 0 east, 1 south, 2 west, 3 north
    private int i, j, way;
    private float speed;
    private int waits;
    private boolean ready;
    // on the player's screen
    public float roll, rollO;
    private int steps;
    private double tx, ty, tz;
    private float tyaw;

    private static final int[] DX = { 1, 0, -1, 0 }, DZ = { 0, 1, 0, -1 };

    public Car(EntityType<? extends Car> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.blocksBuilding = false;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(LOOK, 0);
    }

    public int kind() {
        return this.entityData.get(LOOK) & 7;
    }

    public int colour() {
        return this.entityData.get(LOOK) >> 3;
    }

    public boolean moving() {
        return this.speed > 0.03f;
    }

    public static float length(int kind) {
        return switch (kind) {
            case VAN -> 5.0f;
            case BUS -> 8.6f;
            case TRAIN -> 22;
            default -> 4.0f;
        };
    }

    private static final int[] PAINT = { 0xC8342E, 0x2E5AA8, 0xE8E6E0, 0x2A2C32, 0x8E949C, 0x3E7A5A, 0xD8842E, 0x6A3A6E, 0x9AC4DA, 0x7A2430 };

    /** On its way from this crossing to the next one in some direction. False if there isn't any. */
    boolean begin(Town t, int i, int j, int way, RandomSource r) {
        int a = i + DX[way], b = j - DZ[way];
        if (a < 0 || b < 0 || a >= City.AV.length || b >= City.ST.length) {
            return false;
        }
        this.i = a;
        this.j = b;
        this.way = way;
        int k = r.nextInt(10), kind = k < 6 ? CAR : k < 8 ? TAXI : k < 9 ? VAN : BUS;
        look(kind == TAXI ? 0xF2B824 : kind == BUS ? r.nextBoolean() ? 0xB8302E : 0x2E7A8E : PAINT[r.nextInt(PAINT.length)], kind);
        double f = 0.3 + r.nextFloat() * 0.4;
        Vec3 g = goal(t);
        double x = g.x + (t.middle.getX() + City.AV[i] + 0.5 - (t.middle.getX() + City.AV[a] + 0.5)) * f, z = g.z + (City.ST[j] - City.ST[b]) * f;
        float yaw = way * 90 - 90;
        moveTo(x, t.middle.getY() + 1, z, yaw, 0);
        this.speed = 0.3f;
        this.ready = true;
        return true;
    }

    void look(int colour, int kind) {
        this.entityData.set(LOOK, colour << 3 | kind);
    }

    void train(Town t, int from) {
        this.way = from > 0 ? 2 : 0;
        look(0xE8ECF0, TRAIN);
        moveTo(t.middle.getX() + (from > 0 ? City.EAST - 6 : City.WEST + 6), t.middle.getY() + City.RAIL + 1, t.middle.getZ() + City.ST[1] + 0.5, this.way * 90 - 90, 0);
        this.speed = 0.55f;
        this.ready = true;
    }

    /** The middle of their own lane, just before the crossing they're going to. */
    private Vec3 goal(Town t) {
        double x = t.middle.getX() + City.AV[this.i] + 0.5, z = t.middle.getZ() + City.ST[this.j] + 0.5;
        // on the right: that's south of the middle for whoever goes east, and west of it for whoever goes south
        return new Vec3(x - DX[this.way] * 3.0 - DZ[this.way] * 2.2, t.middle.getY() + 1, z - DZ[this.way] * 3.0 + DX[this.way] * 2.2);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            this.rollO = this.roll;
            double ox = getX(), oz = getZ();
            if (this.steps > 0) {
                double k = 1.0 / this.steps;
                setPos(Mth.lerp(k, getX(), this.tx), Mth.lerp(k, getY(), this.ty), Mth.lerp(k, getZ(), this.tz));
                setYRot(getYRot() + (float) (Mth.wrapDegrees(this.tyaw - getYRot()) * k));
                this.steps--;
            }
            this.roll += (float) Math.sqrt((getX() - ox) * (getX() - ox) + (getZ() - oz) * (getZ() - oz)) * 2.4f;
            return;
        }
        Town t = Town.of((net.minecraft.server.level.ServerLevel) this.level());
        if (!this.ready || t.middle == null || this.tickCount % 40 == 0 && this.level().getNearestPlayer(this, kind() == TRAIN ? 200 : 125) == null) {
            discard();
            return;
        }
        if (kind() == TRAIN) {
            setPos(getX() + DX[this.way] * this.speed, getY(), getZ());
            double x = getX() - t.middle.getX();
            if (x > City.EAST - 5 && this.way == 0 || x < City.WEST + 5 && this.way == 2) {
                discard();
            }
            return;
        }
        Vec3 g = goal(t);
        double dx = g.x - getX(), dz = g.z - getZ(), d = Math.sqrt(dx * dx + dz * dz);
        if (d < 2.4 || dx * DX[this.way] + dz * DZ[this.way] < 0 && d < 9) {
            turn();
            g = goal(t);
            dx = g.x - getX();
            dz = g.z - getZ();
            d = Math.sqrt(dx * dx + dz * dz);
        }
        float want = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90;
        // look along the lane, and not only at the end of it
        if (d > 14) {
            double off = dx * -DZ[this.way] + dz * DX[this.way];
            want = this.way * 90 - 90 + (float) Mth.clamp(off * 14, -38, 38);
        }
        float bend = Mth.wrapDegrees(want - getYRot());
        float go = Math.abs(bend) > 12 ? 0.17f : kind() == BUS ? 0.30f : 0.38f;
        if (this.tickCount % 3 == 0) {
            blocked();
        }
        if (this.waits > 0) {
            go = 0;
        }
        this.speed += Mth.clamp(go - this.speed, -0.06f, 0.014f);
        if (this.speed < 0.004f) {
            this.speed = 0;
            return;
        }
        setYRot(getYRot() + Mth.clamp(bend, -9, 9) * Math.min(1, this.speed * 6));
        float a = getYRot() * Mth.DEG_TO_RAD;
        setPos(getX() - Mth.sin(a) * this.speed, t.middle.getY() + 1, getZ() + Mth.cos(a) * this.speed);
    }

    /** At a crossing: straight on, or round one of the corners. */
    private void turn() {
        for (int k = 0; k < 12; k++) {
            int r = this.random.nextInt(10), w = r < 5 ? this.way : r < 8 ? this.way + 1 & 3 : this.way + 3 & 3;
            if (k > 9) {
                w = this.random.nextInt(4);
            }
            int a = this.i + DX[w], b = this.j - DZ[w];
            if (a >= 0 && b >= 0 && a < City.AV.length && b < City.ST.length && (w != (this.way + 2 & 3) || k > 10)) {
                this.i = a;
                this.j = b;
                this.way = w;
                return;
            }
        }
    }

    /** Whether there's anybody in front. */
    private void blocked() {
        float a = getYRot() * Mth.DEG_TO_RAD, fx = -Mth.sin(a), fz = Mth.cos(a), half = length(kind()) / 2, see = half + 1.2f + this.speed * 11;
        boolean stop = false;
        for (Entity e : this.level().getEntities(this, new AABB(blockPosition()).inflate(see + 3, 2, see + 3), e -> e instanceof LivingEntity || e instanceof Car)) {
            double dx = e.getX() - getX(), dz = e.getZ() - getZ(), ahead = dx * fx + dz * fz, side = Math.abs(dx * -fz + dz * fx), more = e instanceof Car c ? length(c.kind()) / 2 : 0.3;
            if (e instanceof Car c && c.kind() == TRAIN || ahead < half * 0.5) {
                continue;
            }
            if (ahead - more < see && side < (e instanceof Car ? 1.5 : 1.7)) {
                // two that are waiting for each other: the one that has been there for longer goes
                if (e instanceof Car && this.waits > 90 && e.getId() > getId() && Math.abs(Mth.wrapDegrees(e.getYRot() - getYRot())) > 50 && this.level().getNearestPlayer(this, 12) == null) {
                    continue;
                }
                stop = true;
            }
        }
        this.waits = stop ? this.waits + 3 : 0;
        // nobody waits for ever
        if (this.waits > 400 && this.level().getNearestPlayer(this, 40) == null) {
            discard();
        }
    }

    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
        this.tx = x;
        this.ty = y;
        this.tz = z;
        this.tyaw = yaw;
        this.steps = steps + 2;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 160 * 160;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag t) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag t) {
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
