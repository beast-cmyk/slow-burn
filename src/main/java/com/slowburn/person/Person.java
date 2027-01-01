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
    /** Feet that go round with them when they turn on the spot, and how suddenly they've set off. */
    public float step, stepO, stepping, start;
    private float quick;
    private boolean round;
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

    private boolean visits, back;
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
        walk(v.x, v.y, v.z, 1.15);
    }

    public void follow(Player p) {
        this.follows = p == null ? null : p.getUUID();
        this.place = "";
        // whatever they were at can wait
        act("", 0);
        this.there = false;
        this.stands = 0;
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

    // how they're going: how fast they'd like to, how fast they are, and whom or what they're looking at on the way
    private double wish = 0.72, pace;
    private LivingEntity eyes;
    private Vec3 spot;
    private int looks, strolls = 200, chats, chatted;
    private Person chatting;
    private float beside = 1;
    private double px, pz;
    private Vec3 going = Vec3.ZERO;
    private int stands;

    /** Nobody starts or stops all at once. And each of them has a speed of their own. */
    private void ease() {
        var n = this.getNavigation();
        if (n.isDone()) {
            this.pace = 0;
            return;
        }
        double left = 9;
        net.minecraft.world.level.pathfinder.Path p = n.getPath();
        if (p != null && p.getEndNode() != null) {
            var e = p.getEndNode();
            left = Math.sqrt(this.position().distanceToSqr(e.x + 0.5, e.y, e.z + 0.5));
        }
        double to = this.wish * own() * (this.level().isRaining() && this.hears == null && this.follows == null ? 1.12 : 1);
        if (this.follows == null || this.wish < 1) {
            // the last two steps are slower
            to *= net.minecraft.util.Mth.clamp(0.42 + left * 0.28, 0.42, 1);
        }
        if (this.getTarget() == null) {
            this.pace = this.pace <= 0 ? to * 0.45 : this.pace + (to - this.pace) * 0.16;
        } else {
            this.pace = to;
        }
        n.setSpeedModifier(this.pace);
    }

    private double own() {
        return switch (who()) {
            case CASS, THEO -> 0.93;
            case RAF -> 0.88;
            case ISLA, NADIA -> 1.1;
            case WREN, MIRA -> 1.04;
            case OREN -> 0.9;
            default -> 1;
        };
    }

    private boolean walk(double x, double y, double z, double speed) {
        this.wish = speed;
        boolean way = this.getNavigation().moveTo(x, y, z, Math.max(0.3, this.pace));
        return way;
    }

    /** People look where they're going, and at each other, and at nothing in particular. First the eyes, then the head, and then the rest. */
    private void gaze(ServerLevel level) {
        if (--this.looks > 0) {
            if (this.eyes != null && this.eyes.isAlive() && this.eyes.distanceToSqr(this) < 120) {
                this.getLookControl().setLookAt(this.eyes, 14, 20);
            } else if (this.spot != null) {
                this.getLookControl().setLookAt(this.spot.x, this.spot.y, this.spot.z, 9, 14);
            }
            return;
        }
        boolean walks = !this.getNavigation().isDone();
        this.eyes = null;
        this.spot = null;
        this.looks = walks ? 14 + this.random.nextInt(30) : 30 + this.random.nextInt(90);
        int n = this.random.nextInt(10);
        if (n < (walks ? 3 : 5)) {
            // somebody who's near, and that they can see
            List<LivingEntity> l = level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(walks ? 5 : 8, 3, walks ? 5 : 8), e -> e != this && !e.isSpectator() && !e.isInvisible() && (e instanceof Player || e instanceof Person || e instanceof com.slowburn.world.Passer));
            if (!l.isEmpty()) {
                this.eyes = l.get(this.random.nextInt(l.size()));
                if (walks) {
                    this.looks = 12 + this.random.nextInt(14);
                }
                return;
            }
        }
        float a = (this.yBodyRot + (walks ? (this.random.nextFloat() - 0.5f) * 40 : (this.random.nextFloat() - 0.5f) * 110)) * net.minecraft.util.Mth.DEG_TO_RAD;
        this.spot = this.getEyePosition().add(-net.minecraft.util.Mth.sin(a) * 6, walks ? -0.7 : (this.random.nextFloat() - 0.6f) * 3, net.minecraft.util.Mth.cos(a) * 6);
    }

    /** Two of them meet, and stop for a minute. */
    private boolean chat(ServerLevel level) {
        if (this.chatted > 0) {
            this.chatted--;
        }
        if (this.chatting != null) {
            Person o = this.chatting;
            if (--this.chats <= 0 || o.isRemoved() || o.chatting != this || o.hears != null || o.held || o.follows != null || o.distanceToSqr(this) > 20) {
                this.chatting = null;
                this.chatted = 1400 + this.random.nextInt(1800);
                this.entityData.set(SPEAK, 0);
                if (this.chats <= 0 && act().isEmpty()) {
                    act("one.wave", 40);
                }
                return false;
            }
            this.getNavigation().stop();
            this.getLookControl().setLookAt(o, 20, 20);
            face(o.position());
            // by turns: one of them talks, and the other one does what people do who are listening
            boolean mine = (this.chats / 52) % 2 == (getId() < o.getId() ? 0 : 1);
            if (this.chats % 52 == 30) {
                this.entityData.set(SPEAK, mine ? 1 : 0);
                if (!mine && this.random.nextInt(3) > 0) {
                    String[] l = { "one.nod", "one.laugh", "one.tilt", "one.nod", "one.smile", "one.no", "one.shrug" };
                    String c = l[this.random.nextInt(l.length)];
                    act(c, c.equals("one.laugh") || c.equals("one.nod") ? 36 : 60);
                }
            } else if (this.chats % 52 == 4) {
                this.entityData.set(SPEAK, 0);
            }
            return true;
        }
        if (this.chatted > 0 || (this.tickCount + getId()) % 20 != 0 || act().equals("one.sleep") || this.place.endsWith(".home") || level.getNearestPlayer(this, 40) == null) {
            return false;
        }
        for (Person o : level.getEntitiesOfClass(Person.class, this.getBoundingBox().inflate(2.6, 1, 2.6), o -> o != this && o.chatting == null && o.chatted <= 0 && o.hears == null && !o.held && o.follows == null && o.seeks == null && o.leaving <= 0 && !o.act().equals("one.sleep") && !o.place.endsWith(".work"))) {
            if (this.place.endsWith(".work") || !this.hasLineOfSight(o)) {
                continue;
            }
            int n = 200 + this.random.nextInt(220);
            this.chatting = o;
            o.chatting = this;
            this.chats = o.chats = n;
            act("", 0);
            o.act("", 0);
            return true;
        }
        return false;
    }

    /** A few steps one way, and a few back. Only somebody who's working stands in one place all day. */
    private boolean stroll(Town town, String at) {
        if (!this.getNavigation().isDone()) {
            return true;
        }
        if (--this.strolls > 0) {
            return false;
        }
        this.strolls = 9 + this.random.nextInt(18);
        Vec3 home = town.at(at, null);
        if (home == null) {
            return false;
        }
        for (int i = 0; i < 6; i++) {
            double a = this.random.nextDouble() * Math.PI * 2, r = 0.8 + this.random.nextDouble() * 1.9;
            Vec3 v = home.add(Math.cos(a) * r, 0, Math.sin(a) * r);
            BlockPos b = BlockPos.containing(v);
            if (this.level().getBlockState(b).getCollisionShape(this.level(), b).isEmpty() && this.level().getBlockState(b.above()).getCollisionShape(this.level(), b.above()).isEmpty() && !this.level().getBlockState(b.below()).getCollisionShape(this.level(), b.below()).isEmpty()) {
                act("", 0);
                walk(v.x, v.y, v.z, 0.5);
                var way = this.getNavigation().getPath();
                if (way == null || way.getNodeCount() > 7) {
                    // not all the way round the house
                    this.getNavigation().stop();
                    continue;
                }
                return true;
            }
        }
        return false;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ease();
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
            double d = this.distanceToSqr(this.hears);
            if (d > 10.5 && d < 80 && this.tickCount % 10 == 0 && this.act().isEmpty()) {
                // nobody likes shouting
                walk(this.hears.getX(), this.hears.getY(), this.hears.getZ(), 0.6);
            } else if (d < 6.2 && !this.getNavigation().isDone() && !this.back) {
                this.getNavigation().stop();
            } else if (d < 0.75 && this.getNavigation().isDone()) {
                // and nobody likes being stood on
                Vec3 v = this.position().subtract(this.hears.position()).multiply(1, 0, 1);
                v = this.position().add((v.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : v.normalize()).scale(0.9));
                this.back = walk(v.x, v.y, v.z, 0.5);
            }
            if (this.getNavigation().isDone()) {
                this.back = false;
                face(this.hears.position());
            }
            // you look at somebody who's talking to you, and now and then away, to think
            if (--this.looks <= 0) {
                boolean off = this.spot == null && !speaking() && this.random.nextInt(4) == 0;
                this.looks = off ? 14 + this.random.nextInt(16) : 50 + this.random.nextInt(80);
                float a = (this.yBodyRot + (this.random.nextBoolean() ? 32 : -32)) * net.minecraft.util.Mth.DEG_TO_RAD;
                this.spot = off ? this.getEyePosition().add(-net.minecraft.util.Mth.sin(a) * 4, -0.8, net.minecraft.util.Mth.cos(a) * 4) : null;
            }
            if (this.spot != null) {
                this.getLookControl().setLookAt(this.spot.x, this.spot.y, this.spot.z, 8, 10);
            } else {
                this.getLookControl().setLookAt(this.hears, 16, 20);
            }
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
        if (chat(level)) {
            return;
        }
        if ((this.tickCount + getId() * 7) % 20 == 0) {
            day(level);
        }
        if (act().isEmpty() || !this.getNavigation().isDone()) {
            gaze(level);
        }
        if (this.tickCount % 5 == 0) {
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
                if (!room || !walk(front.x, front.y, front.z, 0.8)) {
                    walk(p.getX(), p.getY(), p.getZ(), 0.8);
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
            walk(p.getX(), p.getY(), p.getZ(), this.visits && d < 200 ? 0.85 : 1.2);
        }
    }

    private void face(Vec3 to) {
        double dx = to.x - getX(), dz = to.z - getZ();
        if (dx * dx + dz * dz > 0.04) {
            float yaw = (float) (net.minecraft.util.Mth.atan2(dz, dx) * net.minecraft.util.Mth.RAD_TO_DEG) - 90;
            // the further there is to turn, the quicker; and not for a few degrees at all
            float far = Math.abs(net.minecraft.util.Mth.wrapDegrees(yaw - this.yBodyRot));
            this.round = far > 24 || this.round && far > 3;
            if (this.round) {
                this.yBodyRot = net.minecraft.util.Mth.approachDegrees(this.yBodyRot, yaw, net.minecraft.util.Mth.clamp(far * 0.16f, 1.2f, 9));
                this.setYRot(this.yBodyRot);
            }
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
        if (this.there && d < 12) {
            if (!to.endsWith(".work") && !to.endsWith(".home") && !to.equals("spouse") && !(who() == Who.JUNO && !to.startsWith("square") && !to.startsWith("city")) && !(who() == Who.WREN && to.endsWith(".evening")) && stroll(town, to)) {
                return;
            }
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
            walk(go.x, go.y, go.z, 0.72);
        }
    }

    /** What they do once they're where they should be. */
    private void work(Town town, String at) {
        boolean busy = at.endsWith(".work") || at.endsWith(".home") || at.equals("spouse") || at.endsWith(".city") || who() == Who.JUNO || who() == Who.WREN;
        if (busy) {
            this.yBodyRot = net.minecraft.util.Mth.approachDegrees(this.yBodyRot, town.yaw(at), 30);
        }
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
                String[] idle = { "one.look", "one.behind", "one.think", "one.hips", "one.crossed", "one.neck", "one.sigh", "one.smile" };
                String c = idle[this.random.nextInt(who() == Who.CASS ? 3 : idle.length)];
                act(c, c.equals("one.behind") || c.equals("one.hips") || c.equals("one.crossed") ? 80 + this.random.nextInt(140) : c.equals("one.think") ? 90 : 66);
            }
            return;
        }
        // and a break from it, now and then
        if (!act().isEmpty() && !act().equals(labour()) && this.actLeft > 0) {
            return;
        }
        if (this.random.nextInt(26) == 0) {
            String[] rest = { "one.sigh", "one.neck", "one.look", "one.hips", "one.think" };
            String c = rest[this.random.nextInt(rest.length)];
            act(c, c.equals("one.hips") ? 90 : 78);
            return;
        }
        act(labour(), 0);
    }

    private String labour() {
        return switch (who()) {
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
        };
    }

    /** Somebody they like has just come in. */
    private void notice(ServerLevel level) {
        if (this.call > 0) {
            this.call -= 5;
        }
        if (!this.there && this.getNavigation().isDone()) {
            return;
        }
        Player p = level.getNearestPlayer(this, 7);
        if (!(p instanceof ServerPlayer s) || p.isSpectator() || act().equals("one.sleep")) {
            return;
        }
        if (this.there) {
            // not like an owl, all the time that you're there: for a while, and then again
            if (this.random.nextInt(14) == 0) {
                this.eyes = p;
                this.looks = 50 + this.random.nextInt(60);
            }
        } else {
            // on their way somewhere: a look, and a hand up
            this.eyes = p;
            this.looks = Math.max(this.looks, 12);
        }
        if (this.call > 0) {
            return;
        }
        this.eyes = p;
        this.looks = 70;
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
        } else {
            // beside you, and not behind: at your shoulder while you walk, and turned to you when you've stopped
            Vec3 v = new Vec3(p.getX() - this.px, 0, p.getZ() - this.pz);
            this.px = p.getX();
            this.pz = p.getZ();
            this.going = this.going.scale(0.8).add(v.lengthSqr() > 4 ? Vec3.ZERO : v.scale(0.2));
            boolean moves = this.going.lengthSqr() > 0.0016;
            if (moves) {
                this.stands = 0;
                Vec3 f = this.going.normalize(), side = new Vec3(-f.z, 0, f.x);
                double at = this.position().subtract(p.position()).dot(side);
                if (Math.abs(at) > 0.5) {
                    this.beside = at > 0 ? 1 : -1;
                }
                if (this.tickCount % 4 == 0) {
                    Vec3 to = p.position().add(side.scale(1.25 * this.beside)).add(f.scale(1.5 + this.going.length() * 8));
                    BlockPos b = BlockPos.containing(to);
                    if (!level.getBlockState(b).getCollisionShape(level, b).isEmpty() || !level.getBlockState(b.above()).getCollisionShape(level, b.above()).isEmpty()) {
                        // there isn't room for two: then you first
                        to = p.position().subtract(f.scale(1.3));
                    }
                    double fast = this.going.length() / 0.216, off = this.position().distanceTo(to);
                    walk(to.x, p.getY(), to.z, net.minecraft.util.Mth.clamp(fast * 0.78 + (off - 1.4) * 0.2, 0.5, d > 60 ? 1.45 : 1.3));
                }
                // at the road, and at you, and at the road
                if (--this.looks <= 0) {
                    this.eyes = this.eyes == null && this.random.nextInt(5) < 2 ? p : null;
                    this.looks = this.eyes == null ? 50 + this.random.nextInt(70) : 24 + this.random.nextInt(26);
                }
                Vec3 ahead = this.position().add(f.scale(6));
                if (this.eyes != null) {
                    this.getLookControl().setLookAt(p, 12, 18);
                } else {
                    this.getLookControl().setLookAt(ahead.x, getEyeY() - 0.5, ahead.z, 10, 14);
                }
            } else {
                this.stands++;
                if (d > 9 || d < 0.7) {
                    if (this.tickCount % 6 == 0) {
                        Vec3 w = this.position().subtract(p.position()).multiply(1, 0, 1);
                        w = p.position().add((w.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : w.normalize()).scale(1.7));
                        walk(w.x, p.getY(), w.z, d > 60 ? 1.2 : 0.75);
                    }
                } else if (d < 6) {
                    this.getNavigation().stop();
                    if (this.stands > 25) {
                        face(p.position());
                    }
                }
                if (this.stands < 90) {
                    this.getLookControl().setLookAt(p, 14, 18);
                } else {
                    gaze(level);
                    if (this.stands % 160 == 0 && act().isEmpty() && this.random.nextInt(2) == 0) {
                        String[] idle = { "one.look", "one.behind", "one.sigh", "one.neck", "one.smile" };
                        act(idle[this.random.nextInt(idle.length)], 70);
                    }
                }
            }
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
            float fast = (float) Math.sqrt(vx * vx + vz * vz), on = fast < 0.02f ? Math.min(1, Math.abs(turn) / 5) : 0;
            this.stepO = this.step;
            this.step += Math.min(0.55f, Math.abs(turn) * 0.075f);
            this.stepping += (on - this.stepping) * (on > this.stepping ? 0.45f : 0.18f);
            this.start += (net.minecraft.util.Mth.clamp((fast - this.quick) * 30, -1, 1) - this.start) * 0.2f;
            this.quick = fast;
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
