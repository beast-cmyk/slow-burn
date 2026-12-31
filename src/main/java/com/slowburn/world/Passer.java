package com.slowburn.world;

import com.slowburn.love.Duo;
import com.slowburn.love.Hearts;
import com.slowburn.person.Mood;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Somebody who's only passing by. They walk from corner to corner, look at what there is to be looked at, and are gone again when nobody's there. */
public class Passer extends Mob {
    private static final EntityDataAccessor<Integer> SEED = SynchedEntityData.defineId(Passer.class, EntityDataSerializers.INT), MOOD = SynchedEntityData.defineId(Passer.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> ACT = SynchedEntityData.defineId(Passer.class, EntityDataSerializers.STRING);
    private Street.Corner from, to;
    private float side, pace;
    private int still, stareFor, life;
    private Vec3 stare;
    // on the player's screen
    public String doing = "";
    public int doingSince;

    public Passer(EntityType<? extends Passer> type, Level level) {
        super(type, level);
        this.setInvulnerable(true);
        this.setNoGravity(true);
        this.noPhysics = true;
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes();
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(SEED, 0);
        this.entityData.define(MOOD, 0);
        this.entityData.define(ACT, "");
    }

    void begin(Street.Corner a, Street.Corner b, Vec3 at, RandomSource r) {
        this.from = a;
        this.to = b;
        this.side = (r.nextFloat() - 0.5f) * 1.2f;
        this.pace = 0.075f + r.nextFloat() * 0.045f;
        this.entityData.set(SEED, r.nextInt(1 << 28));
        this.entityData.set(MOOD, r.nextInt(5) == 0 ? Mood.HAPPY.ordinal() : r.nextInt(6) == 0 ? Mood.DREAMY.ordinal() : Mood.CALM.ordinal());
        float yaw = (float) (Mth.atan2(b.z - a.z, b.x - a.x) * Mth.RAD_TO_DEG) - 90;
        this.moveTo(at.x, at.y, at.z, yaw, 0);
        this.yBodyRot = this.yHeadRot = yaw;
    }

    public int seed() {
        return this.entityData.get(SEED);
    }

    public Mood mood() {
        return Mood.values()[Math.floorMod(this.entityData.get(MOOD), Mood.values().length)];
    }

    public String act() {
        return this.entityData.get(ACT);
    }

    /** Stop and look at this. */
    public void look(Vec3 at, int ticks, String act, Mood m) {
        this.stare = at;
        this.stareFor = ticks;
        this.entityData.set(ACT, act);
        this.entityData.set(MOOD, m.ordinal());
    }

    @Override
    protected void customServerAiStep() {
        ServerLevel level = (ServerLevel) this.level();
        this.setDeltaMovement(Vec3.ZERO);
        this.life++;
        if (this.from == null || this.life % 40 == 0 && level.getNearestPlayer(this, 70) == null) {
            this.discard();
            return;
        }
        Vec3 m = Vec3.atLowerCornerOf(Town.of(level).middle);
        // not in anybody's lap
        Player by = level.getNearestPlayer(this, 0.85);
        if (by != null && !by.isSpectator() && !Duo.busy(by)) {
            double ax = getX() - by.getX(), az = getZ() - by.getZ(), l = Math.sqrt(ax * ax + az * az);
            setPos(getX() + (l < 0.01 ? 0.1 : ax / l * 0.1), m.y + 1, getZ() + (l < 0.01 ? 0 : az / l * 0.1));
        }
        if (this.stareFor > 0) {
            if (--this.stareFor == 0) {
                this.entityData.set(ACT, "");
            }
            heading(this.stare.x - getX(), this.stare.z - getZ());
            return;
        }
        if (this.still > 0) {
            this.still--;
            return;
        }
        double ax = this.to.x - this.from.x, az = this.to.z - this.from.z, l = Math.max(0.01, Math.sqrt(ax * ax + az * az));
        // everybody keeps a little to one side
        double gx = m.x + this.to.x - az / l * this.side, gz = m.z + this.to.z + ax / l * this.side, dx = gx - getX(), dz = gz - getZ(), d = Math.sqrt(dx * dx + dz * dz);
        if (d < 0.5) {
            Street.Corner next = null;
            boolean city = Town.of(level).city;
            for (int i = 0; i < 6; i++) {
                Street.Corner c = this.to.to.get(this.random.nextInt(this.to.to.size()));
                if ((c != this.from || i > 3) && (city || !c.city)) {
                    next = c;
                    break;
                }
            }
            this.from = this.to;
            this.to = next == null ? this.from.to.get(0) : next;
            if (this.from.rest && this.random.nextInt(3) > 0) {
                // with whoever's there already, if there's anybody
                java.util.List<Passer> near = level.getEntitiesOfClass(Passer.class, this.getBoundingBox().inflate(4), o -> o != this && o.stareFor > 0);
                Vec3 at = near.isEmpty() ? position().add(this.random.nextGaussian(), 0, this.random.nextGaussian()) : near.get(0).position();
                String[] acts = { "one.laugh", "one.hips", "one.crossed", "one.look", "one.behind", "", "" };
                look(at, 160 + this.random.nextInt(420), acts[this.random.nextInt(acts.length)], this.random.nextInt(3) == 0 ? Mood.CALM : Mood.HAPPY);
            } else if (this.random.nextInt(9) == 0) {
                this.still = 30 + this.random.nextInt(90);
                this.entityData.set(ACT, "");
            }
            return;
        }
        // not through anybody
        Player p = level.getNearestPlayer(this, 1.7);
        double sx = dx / d, sz = dz / d;
        if (p != null) {
            double ex = p.getX() - getX(), ez = p.getZ() - getZ();
            if (ex * sx + ez * sz > 0) {
                double s = ex * -sz + ez * sx > 0 ? -1 : 1;
                sx = sx * 0.35 + -dz / d * s;
                sz = sz * 0.35 + dx / d * s;
                double n = Math.sqrt(sx * sx + sz * sz);
                sx /= n;
                sz /= n;
            }
        }
        if (this.tickCount % 5 == 0 && !level.getEntitiesOfClass(Car.class, this.getBoundingBox().expandTowards(sx * 3, 0, sz * 3).inflate(0.4), c -> c.kind() != Car.TRAIN && c.moving()).isEmpty()) {
            this.still = 12;
            return;
        }
        setPos(getX() + sx * this.pace, m.y + 1, getZ() + sz * this.pace);
        heading(sx, sz);
        if (this.tickCount % 20 == 0) {
            notice(level);
        }
    }

    private void heading(double dx, double dz) {
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90;
        this.setYRot(Mth.approachDegrees(this.getYRot(), yaw, 14));
        this.yBodyRot = this.getYRot();
        this.yHeadRot = this.getYRot();
    }

    /** Two people kissing in the street are worth a look. */
    private void notice(ServerLevel level) {
        for (ServerPlayer p : level.players()) {
            if (this.distanceToSqr(p) < 130) {
                Duo d = Duo.of(p);
                if (d != null && d.clip.startsWith("kiss") && this.random.nextInt(3) > 0) {
                    boolean nice = this.random.nextInt(4) > 0;
                    look(d.at, 50 + this.random.nextInt(60), nice ? this.random.nextBoolean() ? "one.shy" : "one.laugh" : "one.crossed", nice ? Mood.HAPPY : Mood.COLD);
                    Chatter.passing(p, this, "kiss");
                } else if (this.distanceToSqr(p) < 26 && !Hearts.of(p).young) {
                    Chatter.passing(p, this, "");
                }
            }
        }
    }

    @Override
    protected InteractionResult mobInteract(Player p, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND && p instanceof ServerPlayer s) {
            look(p.position(), 70, this.random.nextInt(3) == 0 ? "one.wave" : "", Mood.WARM);
            Chatter.say(s, this);
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide && !this.doing.equals(act())) {
            this.doing = act();
            this.doingSince = this.tickCount;
        }
    }

    @Override
    public boolean hurt(DamageSource s, float much) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }
}
