package com.slowburn.person;

import com.slowburn.love.Bond;
import com.slowburn.love.Hearts;
import com.slowburn.love.Talk;
import com.slowburn.world.Town;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/** One of the people of the town, going about their day. */
public class Person extends PathfinderMob {
    private static final EntityDataAccessor<Integer> WHO = SynchedEntityData.defineId(Person.class, EntityDataSerializers.INT), WEAR = SynchedEntityData.defineId(Person.class, EntityDataSerializers.INT), MOOD = SynchedEntityData.defineId(Person.class, EntityDataSerializers.INT);
    /** What their body is doing besides walking and standing, as the name of a clip. */
    private static final EntityDataAccessor<String> ACT = SynchedEntityData.defineId(Person.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> SPEAK = SynchedEntityData.defineId(Person.class, EntityDataSerializers.INT);

    /** Being held, danced with or kissed: they aren't walking anywhere. */
    public boolean held;
    public boolean dressedUp;
    private ServerPlayer hears;
    private UUID follows, spouse;
    private int actLeft, talking, stuck, gone, call;
    private String place = "";
    private boolean there;
    /** Somebody they've got something to say to, and how much longer they'll go on looking for them. */
    private ServerPlayer seeks;
    private int seeking, leaving;
    // on the player's screen: when they began to do what they're doing, and what they look like while they change
    public String doing = "";
    public int doingSince;
    public float swayX, swayZ, spin;
    private double lx, lz;
    private float ly;

    public Person(EntityType<? extends Person> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.setInvulnerable(true);
        if (this.getNavigation() instanceof GroundPathNavigation n) {
            n.setCanOpenDoors(true);
        }
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.ATTACK_DAMAGE, 6).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(WHO, 0);
        this.entityData.define(WEAR, Wear.BAKER.ordinal());
        this.entityData.define(MOOD, 0);
        this.entityData.define(ACT, "");
        this.entityData.define(SPEAK, 0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new OpenDoorGoal(this, true));
    }

    public void be(Who w) {
        this.entityData.set(WHO, w.ordinal());
        wear(w.day);
    }

    public Who who() {
        return Who.at(this.entityData.get(WHO));
    }

    public Wear wear() {
        Wear w = Wear.at(this.entityData.get(WEAR));
        return w == null ? who().day : w;
    }

    public void wear(Wear w) {
        this.entityData.set(WEAR, w.ordinal());
    }

    public Mood mood() {
        return Mood.values()[Math.floorMod(this.entityData.get(MOOD), Mood.values().length)];
    }

    public void feel(Mood m) {
        this.entityData.set(MOOD, m.ordinal());
    }

    public String act() {
        return this.entityData.get(ACT);
    }

    /** Do something for so long, or until something else (0). */
    public void act(String clip, int ticks) {
        this.entityData.set(ACT, clip);
        this.actLeft = ticks;
    }

    /** Their mouth moves for as long as it takes to say so much. */
    public void speak(String s) {
        this.talking = Math.min(400, 8 + (int) (s.length() / 0.82f));
        this.entityData.set(SPEAK, 1);
        CompoundTag t = new CompoundTag();
        t.putInt("id", getId());
        t.putString("s", s);
        com.slowburn.net.Net.around(this, "voice", t);
    }

    public boolean speaking() {
        return this.entityData.get(SPEAK) != 0;
    }

    /** Stand still and listen to somebody. */
    public void hear(ServerPlayer p) {
        this.hears = p;
        this.getNavigation().stop();
        act("", 0);
    }

    public void heard() {
        this.hears = null;
        this.held = false;
        this.gone = 40;
        this.place = "";
        feel(Mood.CALM);
        act("", 0);
    }

    /** Stay just here for a while, whatever the hour. */
    public void stay(int ticks) {
        this.gone = ticks;
        this.getNavigation().stop();
        this.there = false;
        this.place = "";
    }

    /** Go after them, and have it out. */
    public void after(ServerPlayer p) {
        this.seeks = p;
        this.seeking = 700;
        this.leaving = 0;
        this.visits = false;
    }

    private boolean visits;
    private Vec3 stood = Vec3.ZERO;
    private int calm;

    /** Go up to them, only because they'd like to. */
    public void visit(ServerPlayer p) {
        after(p);
        this.seeking = 900;
        this.visits = true;
        this.calm = 0;
        act("", 0);
    }

    public boolean seeking() {
        return this.seeks != null;
    }

    /** Get away from here, quickly. */
    public void away(ServerPlayer p) {
        this.leaving = 160;
        this.seeks = null;
        this.there = false;
        this.gone = 0;
        Vec3 v = this.position().subtract(p.position()).multiply(1, 0, 1);
        v = this.position().add((v.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : v.normalize()).scale(14));
        this.getNavigation().moveTo(v.x, v.y, v.z, 1.15);
    }

    public void follow(Player p) {
        this.follows = p == null ? null : p.getUUID();
        this.place = "";
    }

    public boolean following(Player p) {
        return p.getUUID().equals(this.follows);
    }

    public boolean following() {
        return this.follows != null;
    }

    /** Whose house they live in now. */
    public void live(Player p) {
        this.spouse = p == null ? null : p.getUUID();
        this.place = "";
    }

    // ------------------------------------------------------------------ the day

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (this.talking > 0 && --this.talking == 0) {
            this.entityData.set(SPEAK, 0);
        }
        if (this.actLeft > 0 && --this.actLeft == 0) {
            this.entityData.set(ACT, "");
        }
        if (this.held) {
            this.getNavigation().stop();
            return;
        }
        if (this.hears != null) {
            if (this.hears.isRemoved() || this.hears.level() != this.level() || Talk.of(this.hears) == null) {
                heard();
                return;
            }
            this.getNavigation().stop();
            this.getLookControl().setLookAt(this.hears, 30, 30);
            face(this.hears.position());
            return;
        }
        ServerLevel level = (ServerLevel) this.level();
        if (this.leaving > 0) {
            this.leaving--;
            return;
        }
        if (this.seeks != null) {
            seek(level);
            return;
        }
        if (this.follows != null) {
            Player p = level.getPlayerByUUID(this.follows);
            if (p != null) {
                alongside(level, p);
                return;
            }
        }
        if (this.gone > 0) {
            this.gone--;
            return;
        }
        if ((this.tickCount + getId() * 7) % 20 == 0) {
            day(level);
        }
        if (this.there && this.tickCount % 5 == 0) {
            notice(level);
        }
    }

    private void seek(ServerLevel level) {
        ServerPlayer p = this.seeks;
        if (--this.seeking <= 0 || p.isRemoved() || p.level() != level || !p.isAlive()) {
            this.seeks = null;
            return;
        }
        this.getLookControl().setLookAt(p, 40, 40);
        double d = this.distanceToSqr(p);
        if (Talk.of(p) != null || com.slowburn.love.Duo.busy(p)) {
            // not in the middle of it. they stand there and look
            if (d < 36) {
                this.getNavigation().stop();
                face(p.position());
                return;
            }
        } else if (this.visits && d < 9) {
            // not while they're running, or fighting for their life
            if (p.position().distanceToSqr(this.stood) > 0.6 || p.hurtTime > 0 || p.isUsingItem() || p.containerMenu != p.inventoryMenu) {
                this.stood = p.position();
                this.calm = 0;
            }
            // and where they can be seen, if there's a way round
            boolean seen = this.position().subtract(p.position()).multiply(1, 0, 1).normalize().dot(p.getLookAngle().multiply(1, 0, 1).normalize()) > 0.72;
            if (++this.calm > (seen ? 22 : 110)) {
                this.seeks = null;
                this.getNavigation().stop();
                Talk.comes(p, this);
                return;
            }
            if (d < 6 && (seen || this.calm > 90)) {
                this.getNavigation().stop();
                face(p.position());
                return;
            }
            if (this.tickCount % 8 == 0) {
                Vec3 front = p.position().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(2.1));
                boolean room = level.noCollision(null, new net.minecraft.world.phys.AABB(front.x - 0.3, front.y + 0.1, front.z - 0.3, front.x + 0.3, front.y + 1.7, front.z + 0.3));
                if (!room || !this.getNavigation().moveTo(front.x, front.y, front.z, 0.8)) {
                    this.getNavigation().moveTo(p, 0.8);
                }
            }
            return;
        } else if (d < 7) {
            this.seeks = null;
            this.getNavigation().stop();
            Talk.begin(p, this);
            return;
        }
        if (this.tickCount % 8 == 0) {
            this.getNavigation().moveTo(p, this.visits && d < 200 ? 0.85 : 1.2);
        }
    }

    private void face(Vec3 to) {
        double dx = to.x - getX(), dz = to.z - getZ();
        if (dx * dx + dz * dz > 0.04) {
            float yaw = (float) (net.minecraft.util.Mth.atan2(dz, dx) * net.minecraft.util.Mth.RAD_TO_DEG) - 90;
            this.yBodyRot = net.minecraft.util.Mth.approachDegrees(this.yBodyRot, yaw, 9);
            this.setYRot(this.yBodyRot);
        }
    }

    /** Where they ought to be at this hour. */
    private String now(long t, boolean rain) {
        Who w = who();
        Town town = Town.of((ServerLevel) this.level());
        if (town.city) {
            long d = this.level().getDayTime() / 24000;
            // some of them are in the city for lunch, and two of them have something to do there in the evening
            if (t >= 7000 && t < 10600 && !rain && (d + w.ordinal()) % 3 == 0) {
                return "city." + w.ordinal();
            }
            if (t >= 11800 && t < 16500 && d % 3 == 1 && (w == Who.JUNO || w == Who.CASS) && this.spouse == null) {
                return w.id() + ".city";
            }
        }
        if (t >= 14500 && t < 23200 && w != Who.WREN && w != Who.RAF && !(w == Who.JUNO && t < 17500) && !(w == Who.NADIA && t < 19000)) {
            return this.spouse != null ? "spouse" : w.id() + ".home";
        }
        if (t >= 11200 && t < 14500 || t >= 14500 && t < 23200) {
            if (this.spouse != null && t > 13200) {
                return "spouse";
            }
            return rain && w != Who.WREN && w != Who.NADIA ? "tavern" : w.id() + ".evening";
        }
        return t >= 5600 && t < 6800 && !rain && w.ordinal() % 2 == 0 ? "square." + w.ordinal() : w.id() + ".work";
    }

    private void day(ServerLevel level) {
        Town town = Town.of(level);
        String to = now(level.getDayTime() % 24000, level.isRaining());
        Vec3 at = to.equals("spouse") ? town.home(level, this.spouse) : town.at(to, null);
        if (at == null) {
            return;
        }
        if (!to.equals(this.place)) {
            this.place = to;
            this.there = false;
            this.stuck = 0;
            act("", 0);
        }
        double d = this.position().distanceToSqr(at);
        if (this.there && d < 9) {
            work(town, to);
            return;
        }
        if (d < 1.7) {
            this.there = true;
            this.getNavigation().stop();
            this.moveTo(at.x, at.y, at.z, town.yaw(to), 0);
            this.yBodyRot = town.yaw(to);
            this.yHeadRot = this.yBodyRot;
            work(town, to);
            return;
        }
        this.there = false;
        boolean seen = level.getNearestPlayer(this, 40) != null;
        // too far to walk, or stuck, and nobody is looking: be there
        if (d > 2600 && (!seen || this.stuck > 6) || this.stuck > 14 && !seen || this.stuck > 60) {
            this.moveTo(at.x, at.y, at.z, town.yaw(to), 0);
            this.stuck = 0;
            return;
        }
        if (this.getNavigation().isDone()) {
            this.stuck++;
            Vec3 go = at;
            if (d > 400) {
                Vec3 v = at.subtract(this.position()).normalize().scale(17);
                BlockPos g = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(this.position().add(v)));
                go = Vec3.atBottomCenterOf(g);
            }
            this.getNavigation().moveTo(go.x, go.y, go.z, 0.72);
        }
    }

    /** What they do once they're where they should be. */
    private void work(Town town, String at) {
        this.yBodyRot = town.yaw(at);
        if (at.endsWith(".home") || at.equals("spouse")) {
            long t = this.level().getDayTime() % 24000;
            feel(t > 16000 ? Mood.SLEEPY : Mood.CALM);
            act(t > 16000 && t < 23000 && !at.equals("spouse") ? "one.sleep" : "one.behind", 0);
            return;
        }
        if (!at.endsWith(".work")) {
            if (who() == Who.JUNO && (at.endsWith(".evening") || at.endsWith(".city"))) {
                act("one.sing", 0);
                feel(Mood.HAPPY);
            } else if (who() == Who.WREN && at.endsWith(".evening")) {
                act("one.moon", 0);
                feel(Mood.DREAMY);
            } else if (this.random.nextInt(9) == 0) {
                String[] idle = { "", "one.look", "one.behind", "one.hips", "one.laugh", "one.crossed" };
                act(idle[this.random.nextInt(who() == Who.CASS ? 3 : 6)], 60 + this.random.nextInt(140));
            }
            return;
        }
        act(switch (who()) {
            case MIRA -> "one.knead";
            case CASS -> "one.write";
            case JUNO -> "one.sing";
            case THEO -> "one.fish";
            case ISLA -> "one.write";
            case RAF -> "one.lean";
            case WREN -> "one.moon";
            case DEV -> "one.hammer";
            case NADIA -> "one.sword";
            case OREN -> "one.read";
        }, 0);
    }

    /** Somebody they like has just come in. */
    private void notice(ServerLevel level) {
        if (this.call > 0) {
            this.call -= 5;
        }
        Player p = level.getNearestPlayer(this, 7);
        if (!(p instanceof ServerPlayer s) || p.isSpectator() || act().equals("one.sleep")) {
            return;
        }
        this.getLookControl().setLookAt(p, 20, 20);
        if (this.call > 0) {
            return;
        }
        this.call = 700 + this.random.nextInt(900);
        Bond b = Hearts.of(s).with(who());
        if (b.hurt >= 40) {
            feel(Mood.COLD);
        } else if (b.together()) {
            feel(Mood.LOVE);
            act("one.wave", 40);
        } else if (b.state == Bond.State.CRUSH || b.heat >= 45) {
            feel(Mood.SHY);
        } else if (b.love >= 90) {
            feel(Mood.WARM);
            act("one.wave", 40);
        }
        Talk.murmur(s, this, b);
    }

    // ------------------------------------------------------------------ going along with you

    private void alongside(ServerLevel level, Player p) {
        LivingEntity foe = null;
        if (this.tickCount % 4 == 0 || getTarget() != null) {
            List<Monster> l = level.getEntitiesOfClass(Monster.class, p.getBoundingBox().inflate(9), m -> m.isAlive() && this.hasLineOfSight(m));
            double best = 1.0E9;
            for (Monster m : l) {
                double d = m.distanceToSqr(this);
                if (d < best) {
                    best = d;
                    foe = m;
                }
            }
            setTarget(foe);
        }
        if (getTarget() != null) {
            this.getLookControl().setLookAt(getTarget(), 30, 30);
            this.getNavigation().moveTo(getTarget(), 1.15);
            if (this.distanceToSqr(getTarget()) < 5 && this.tickCount % 18 == 0) {
                this.swing(InteractionHand.MAIN_HAND);
                this.doHurtTarget(getTarget());
            }
            return;
        }
        double d = this.distanceToSqr(p);
        if (d > 900) {
            Vec3 b = p.position().subtract(p.getLookAngle().multiply(1, 0, 1).normalize().scale(1.5));
            this.moveTo(b.x, p.getY(), b.z, p.getYRot(), 0);
        } else if (d > 9) {
            if (this.tickCount % 6 == 0) {
                this.getNavigation().moveTo(p, d > 60 ? 1.25 : 0.95);
            }
        } else {
            this.getNavigation().stop();
            this.getLookControl().setLookAt(p, 20, 20);
        }
    }

    // ------------------------------------------------------------------ what can happen to them

    @Override
    protected InteractionResult mobInteract(Player p, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (p instanceof ServerPlayer s) {
            Talk.begin(s, this);
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    @Override
    public boolean hurt(DamageSource s, float much) {
        if (s.getEntity() instanceof ServerPlayer p && !p.isCreative() && !this.held && this.hears != p) {
            Talk.struck(p, this);
        }
        return s.getEntity() instanceof Player p && p.isCreative() && p.isShiftKeyDown() && super.hurt(s, much);
    }

    @Override
    public boolean isPushable() {
        return !this.held && super.isPushable();
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    public Component getName() {
        return Component.literal(who().first());
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            if (!this.doing.equals(act())) {
                this.doing = act();
                this.doingSince = this.tickCount;
            }
            // skirts and long hair lag behind
            float yaw = this.yBodyRot * net.minecraft.util.Mth.DEG_TO_RAD, c = net.minecraft.util.Mth.cos(yaw), s = net.minecraft.util.Mth.sin(yaw);
            double vx = getX() - this.lx, vz = getZ() - this.lz;
            this.lx = getX();
            this.lz = getZ();
            if (vx * vx + vz * vz > 4) {
                vx = vz = 0;
            }
            float left = (float) (vx * c + vz * s), ahead = (float) (-vx * s + vz * c), turn = net.minecraft.util.Mth.wrapDegrees(this.yBodyRot - this.ly);
            this.ly = this.yBodyRot;
            this.swayX += (net.minecraft.util.Mth.clamp(-left * 14, -2.5f, 2.5f) - this.swayX) * 0.2f;
            this.swayZ += (net.minecraft.util.Mth.clamp(-ahead * 12, -2.6f, 2.6f) - this.swayZ) * 0.2f;
            this.spin += (net.minecraft.util.Mth.clamp(turn * 0.05f, -1, 1) - this.spin) * 0.15f;
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        t.putInt("who", this.entityData.get(WHO));
        if (this.follows != null) {
            t.putUUID("follows", this.follows);
        }
        if (this.spouse != null) {
            t.putUUID("spouse", this.spouse);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        be(Who.at(t.getInt("who")));
        this.follows = t.hasUUID("follows") ? t.getUUID("follows") : null;
        this.spouse = t.hasUUID("spouse") ? t.getUUID("spouse") : null;
    }
}
