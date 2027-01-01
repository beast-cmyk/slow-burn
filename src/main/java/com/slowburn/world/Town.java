package com.slowburn.world;

import com.slowburn.Reg;
import com.slowburn.SlowBurn;
import com.slowburn.love.Talk;
import com.slowburn.person.Person;
import com.slowburn.person.Who;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Lantern Bay: where it is, and where everything in it is. */
public class Town extends SavedData {
    public BlockPos middle;
    public boolean built;
    /** The city behind it: whether it's there, and whether it's going up. */
    public boolean city, growing;
    private final Map<String, float[]> spots = new HashMap<>();
    // while it's being built
    private Iterator<Map.Entry<Long, BlockState>> work;
    private List<BlockPos> joins;
    private int column;
    private Draw plan;
    private UUID waiting;
    private int look;

    public static Town of(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(Town::load, Town::new, "slowburn_town");
    }

    // ------------------------------------------------------------------ where things are

    /** A place by its name, or null. "spouse" and "home" depend on whose. */
    public Vec3 at(String name, ServerPlayer p) {
        if (this.middle == null) {
            return null;
        }
        if (p != null && name.equals("home")) {
            return home(p.serverLevel(), p.getUUID());
        }
        float[] s = this.spots.get(name);
        return s == null ? null : new Vec3(this.middle.getX() + s[0], this.middle.getY() + s[1], this.middle.getZ() + s[2]);
    }

    private boolean mended;

    /** What was built badly, in towns that are there already. */
    public void mend(ServerLevel level) {
        Vec3 out = at("lighthouse", null), in = at("wren.home", null);
        if (this.mended || !this.built || out == null || in == null) {
            return;
        }
        // the lighthouse had a door, and behind it a wall at the height of your head
        BlockPos p = BlockPos.containing(out.add(in).scale(0.5)).above();
        if (level.isLoaded(p)) {
            this.mended = true;
            if (level.getBlockState(p).is(net.minecraft.world.level.block.Blocks.WHITE_CONCRETE) && !level.getBlockState(p.below()).is(net.minecraft.world.level.block.Blocks.WHITE_CONCRETE)) {
                level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            }
        }
    }

    public float yaw(String name) {
        float[] s = this.spots.get(name);
        return s == null ? 0 : s[3];
    }

    public boolean near(Vec3 p, String name, double far) {
        Vec3 a = at(name, null);
        return a != null && a.distanceToSqr(p) < far * far;
    }

    /** Where a married couple lives: by the player's own bed if it's in this world, or in the cottage. */
    public Vec3 home(ServerLevel level, UUID who) {
        ServerPlayer p = who == null ? null : level.getServer().getPlayerList().getPlayer(who);
        if (p != null && p.getRespawnPosition() != null && p.getRespawnDimension() == level.dimension() && level.isLoaded(p.getRespawnPosition())) {
            BlockPos b = p.getRespawnPosition();
            for (BlockPos q : BlockPos.betweenClosed(b.offset(-2, 0, -2), b.offset(2, 0, 2))) {
                if (level.getBlockState(q).getCollisionShape(level, q).isEmpty() && level.getBlockState(q.above()).getCollisionShape(level, q.above()).isEmpty() && !level.getBlockState(q.below()).getCollisionShape(level, q.below()).isEmpty()) {
                    return Vec3.atBottomCenterOf(q);
                }
            }
        }
        return at("cottage", null);
    }

    // ------------------------------------------------------------------ building it

    /** Somebody has opened the letter: find somewhere not too far off, and begin. */
    public boolean begin(ServerLevel level, ServerPlayer p) {
        if (this.middle != null) {
            return false;
        }
        BlockPos from = p.blockPosition(), best = null;
        double least = 1.0E9;
        float yaw = p.getYRot() * net.minecraft.util.Mth.DEG_TO_RAD;
        for (int ring = 0; ring < 3; ring++) {
            for (int i = 0; i < 9; i++) {
                double a = yaw + (i % 2 == 0 ? 1 : -1) * (i + 1) / 2 * 0.7, d = 110 + ring * 90;
                int x = from.getX() - (int) (Math.sin(a) * d), z = from.getZ() + (int) (Math.cos(a) * d);
                double s = score(level, x, z) + ring * 3;
                if (s < least) {
                    least = s;
                    best = new BlockPos(x, height(level, x, z), z);
                }
            }
            if (least < 5 + ring * 3) {
                break;
            }
        }
        this.middle = best.atY(net.minecraft.util.Mth.clamp(mean(level, best), level.getSeaLevel(), 170));
        this.waiting = p.getUUID();
        this.column = 0;
        setDirty();
        return true;
    }

    private static int height(ServerLevel level, int x, int z) {
        return level.getChunkSource().getGenerator().getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, level.getChunkSource().randomState()) - 1;
    }

    /** How uneven the ground is. Being under the sea counts as well. */
    private static double score(ServerLevel level, int x, int z) {
        double sum = 0, all = 0;
        int n = 0;
        for (int i = -70; i <= 100; i += 28) {
            for (int k = -170; k <= 50; k += 27) {
                if (k > -45 && Math.abs(i) > 45) {
                    continue;
                }
                double h = height(level, x + i, z + k);
                sum += h;
                all += h * h;
                n++;
                if (h < level.getSeaLevel() - 3) {
                    all += 60;
                }
            }
        }
        return Math.sqrt(Math.max(0, all / n - sum / n * (sum / n)));
    }

    private static int mean(ServerLevel level, BlockPos m) {
        double sum = 0;
        int n = 0;
        for (int i = -40; i <= 60; i += 20) {
            for (int k = -130; k <= 30; k += 20) {
                sum += Math.max(level.getSeaLevel(), height(level, m.getX() + i, m.getZ() + k));
                n++;
            }
        }
        return (int) Math.round(sum / n);
    }

    private static final int EDGE = 9;

    /** Some of the work, every tick until it's done. */
    public void build(ServerLevel level) {
        if (this.middle == null || this.built) {
            return;
        }
        if (this.plan == null) {
            this.plan = new Draw(RandomSource.create(level.getSeed() ^ this.middle.asLong()));
            this.plan.town();
            this.plan.spots.forEach((k, s) -> this.spots.put(k, new float[] { s.x(), s.y(), s.z(), s.yaw() }));
            this.work = this.plan.blocks.entrySet().iterator();
            this.joins = new ArrayList<>();
        }
        long until = System.nanoTime() + 32_000_000L;
        int wide = Draw.EAST - Draw.WEST + 1 + EDGE * 2, deep = Draw.SOUTH - Draw.NORTH + 1 + EDGE * 2;
        while (this.column < wide * deep) {
            column(level, Draw.WEST - EDGE + this.column % wide, Draw.NORTH - EDGE + this.column / wide, Draw.WEST, Draw.EAST, Draw.NORTH, Draw.SOUTH, Draw.HIGH);
            this.column++;
            if (System.nanoTime() > until) {
                tell(level, (int) (this.column * 60L / (wide * deep)));
                return;
            }
        }
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        while (this.work.hasNext()) {
            Map.Entry<Long, BlockState> e = this.work.next();
            long k = e.getKey();
            at.set(this.middle.getX() + BlockPos.getX(k), this.middle.getY() + BlockPos.getY(k), this.middle.getZ() + BlockPos.getZ(k));
            BlockState s = e.getValue();
            level.setBlock(at, s, 2 | 16);
            if (s.getBlock() instanceof CrossCollisionBlock || s.getBlock() instanceof WallBlock || s.getBlock() instanceof StairBlock) {
                this.joins.add(at.immutable());
            }
            if (System.nanoTime() > until) {
                tell(level, 60 + (int) (this.joins.size() / 40f));
                return;
            }
        }
        for (BlockPos p : this.joins) {
            BlockState s = level.getBlockState(p), t = Block.updateFromNeighbourShapes(s, level, p);
            if (t != s && !t.isAir()) {
                level.setBlock(p, t, 2 | 16);
            }
        }
        this.built = true;
        this.growing = com.slowburn.Conf.CITY.get();
        this.plan = null;
        this.work = null;
        this.joins = null;
        setDirty();
        people(level);
        arrive(level);
    }

    /** One column of the ground: level in the middle, and going back to how it was towards the edge. */
    private void column(ServerLevel level, int x, int z, int west, int east, int north, int south, int high) {
        int wx = this.middle.getX() + x, wz = this.middle.getZ() + z, y0 = this.middle.getY();
        int h = level.getHeight(Heightmap.Types.WORLD_SURFACE, wx, wz) - 1;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(wx, h, wz);
        // down through trees and water to what's really the ground
        while (h > level.getMinBuildHeight() + 2) {
            BlockState s = level.getBlockState(p);
            if (!s.isAir() && !s.is(net.minecraft.tags.BlockTags.LEAVES) && !s.is(net.minecraft.tags.BlockTags.LOGS) && s.getFluidState().isEmpty() && !s.getCollisionShape(level, p).isEmpty()) {
                break;
            }
            h--;
            p.setY(h);
        }
        int out = Math.max(Math.max(west - x, x - east), Math.max(north - z, z - south));
        boolean in = out <= 0;
        int want = in ? y0 : Math.round(net.minecraft.util.Mth.lerp(net.minecraft.util.Mth.clamp(out / (float) (EDGE + 1), 0, 1), y0, h));
        boolean wet = !in && h < level.getSeaLevel() - 1 && want < level.getSeaLevel();
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState(), dirt = Blocks.DIRT.defaultBlockState();
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, wx, wz) + 1;
        for (int y = Math.max(top, in ? y0 + high : 0); y > want; y--) {
            p.setY(y);
            if (!level.getBlockState(p).isAir() && !(wet && y < level.getSeaLevel())) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
            }
        }
        for (int y = Math.min(h, want - 3); y <= want; y++) {
            p.setY(y);
            level.setBlock(p, y == want && !wet ? grass : y > want - 4 ? dirt : Blocks.STONE.defaultBlockState(), 2 | 16);
        }
        if (in && z > City.SOUTH && Draw.rise(x, z) == 0 && z < 28 && Math.floorMod((wx * 73428767 ^ wz * 91278341) >> 7, 9) == 0) {
            p.setY(want + 1);
            level.setBlock(p, Blocks.GRASS.defaultBlockState(), 2 | 16);
        }
    }

    // the city, a piece at a time
    private List<java.util.function.Consumer<Draw>> parts;
    private City city_;
    private int part, tellTo;

    /** The same for the city, once the town's there. People can already walk about in it while it goes up. */
    public void grow(ServerLevel level) {
        if (!this.built || this.city || !this.growing) {
            return;
        }
        if (this.city_ == null) {
            this.city_ = new City(RandomSource.create(level.getSeed() ^ this.middle.asLong() ^ 77));
            this.parts = this.city_.parts();
            this.part = -1;
            this.column = 0;
            this.work = null;
        }
        long until = System.nanoTime() + 24_000_000L;
        int wide = City.EAST - City.WEST + 1 + EDGE * 2, deep = City.SOUTH - City.NORTH + 1 + EDGE * 2;
        while (this.column < wide * deep) {
            // from the old town outwards
            int x = City.WEST - EDGE + this.column % wide, z = City.SOUTH + EDGE - this.column / wide;
            this.column++;
            if (z > City.SOUTH && x >= Draw.WEST - 1 && x <= Draw.EAST + 1) {
                continue;
            }
            column(level, x, z, City.WEST, City.EAST, City.NORTH, City.SOUTH, City.HIGH);
            if (System.nanoTime() > until) {
                rising(level, (int) (this.column * 45L / (wide * deep)));
                return;
            }
        }
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        while (true) {
            if (this.work == null || !this.work.hasNext()) {
                if (this.joins != null) {
                    join(level);
                }
                if (++this.part >= this.parts.size()) {
                    break;
                }
                Draw d = new Draw(RandomSource.create(level.getSeed() + this.part * 31L));
                this.city_.draw(this.parts.get(this.part), d);
                d.spots.forEach((k, s) -> this.spots.put(k, new float[] { s.x(), s.y(), s.z(), s.yaw() }));
                this.work = d.blocks.entrySet().iterator();
                this.joins = new ArrayList<>();
                rising(level, 45 + this.part * 55 / this.parts.size());
                if (System.nanoTime() > until) {
                    return;
                }
            }
            while (this.work.hasNext()) {
                Map.Entry<Long, BlockState> e = this.work.next();
                long k = e.getKey();
                at.set(this.middle.getX() + BlockPos.getX(k), this.middle.getY() + BlockPos.getY(k), this.middle.getZ() + BlockPos.getZ(k));
                BlockState s = e.getValue();
                level.setBlock(at, s, 2 | 16);
                if (s.getBlock() instanceof CrossCollisionBlock || s.getBlock() instanceof WallBlock || s.getBlock() instanceof StairBlock) {
                    this.joins.add(at.immutable());
                }
                if (System.nanoTime() > until) {
                    return;
                }
            }
        }
        this.city = true;
        this.growing = false;
        this.city_ = null;
        this.parts = null;
        this.work = null;
        this.joins = null;
        setDirty();
        fish(level);
        for (ServerPlayer p : level.players()) {
            p.sendSystemMessage(net.minecraft.network.chat.Component.translatable("slowburn.city.done").withStyle(net.minecraft.network.chat.Style.EMPTY.withColor(0xFFD28A)));
        }
    }

    private void join(ServerLevel level) {
        for (BlockPos p : this.joins) {
            BlockState s = level.getBlockState(p), t = Block.updateFromNeighbourShapes(s, level, p);
            if (t != s && !t.isAir()) {
                level.setBlock(p, t, 2 | 16);
            }
        }
        this.joins = null;
    }

    private void rising(ServerLevel level, int done) {
        if (++this.tellTo % 10 == 0) {
            for (ServerPlayer p : level.players()) {
                if (near(p.position(), "square", 400)) {
                    p.displayClientMessage(net.minecraft.network.chat.Component.translatable("slowburn.city.building", Math.min(99, done)), true);
                }
            }
        }
    }

    /** Somebody has to live in all that water. */
    private void fish(ServerLevel level) {
        Vec3 t = at("tank", null);
        if (t == null) {
            return;
        }
        for (int i = 0; i < 26; i++) {
            net.minecraft.world.entity.Mob f = i % 9 == 8 ? net.minecraft.world.entity.EntityType.TURTLE.create(level) : i % 4 == 3 ? net.minecraft.world.entity.EntityType.PUFFERFISH.create(level) : net.minecraft.world.entity.EntityType.TROPICAL_FISH.create(level);
            if (f != null) {
                double x = t.x + level.random.nextInt(23) - 11, z = t.z + (level.random.nextBoolean() ? level.random.nextInt(5) - 2 : 11 + level.random.nextInt(3));
                f.moveTo(x, t.y + level.random.nextInt(4) - 2, z, level.random.nextInt(360), 0);
                f.finalizeSpawn(level, level.getCurrentDifficultyAt(f.blockPosition()), net.minecraft.world.entity.MobSpawnType.STRUCTURE, null, null);
                f.setPersistenceRequired();
                level.addFreshEntity(f);
            }
        }
    }

    /** Whether a place is anywhere in the town or the city. */
    public boolean covers(double x, double z) {
        if (this.middle == null) {
            return false;
        }
        int a = (int) Math.floor(x) - this.middle.getX(), b = (int) Math.floor(z) - this.middle.getZ();
        return a >= Draw.WEST && a <= Draw.EAST && b >= Draw.NORTH && b <= Draw.SOUTH || this.city && City.in(a, b);
    }

    private void tell(ServerLevel level, int done) {
        if (++this.look % 10 == 0 && this.waiting != null) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(this.waiting);
            if (p != null) {
                p.displayClientMessage(net.minecraft.network.chat.Component.translatable("slowburn.building", Math.min(99, done)), true);
            }
        }
    }

    /** Everybody comes out. */
    private void people(ServerLevel level) {
        for (Who w : Who.values()) {
            Vec3 at = at(w.id() + ".work", null);
            if (at == null) {
                SlowBurn.LOG.error("{} has nowhere to go", w);
                continue;
            }
            Person p = Reg.PERSON.get().create(level);
            p.be(w);
            p.moveTo(at.x, at.y, at.z, yaw(w.id() + ".work"), 0);
            level.addFreshEntity(p);
        }
    }

    private void arrive(ServerLevel level) {
        ServerPlayer p = this.waiting == null ? null : level.getServer().getPlayerList().getPlayer(this.waiting);
        this.waiting = null;
        if (p != null) {
            LetterItem.go(p);
        }
    }

    // ------------------------------------------------------------------ everybody in it

    public static Person find(ServerLevel level, Who w) {
        for (net.minecraft.world.entity.Entity e : level.getAllEntities()) {
            if (e instanceof Person p && p.who() == w && p.isAlive()) {
                return p;
            }
        }
        return null;
    }

    /** They all come to the garden and sit on both sides of the way to the arch, or go home again. */
    public void guests(ServerLevel level, Person not, boolean off) {
        int i = 0;
        for (Who w : Who.values()) {
            Person p = find(level, w);
            if (p == null || p == not || Talk.busy(p)) {
                continue;
            }
            if (off) {
                p.dressedUp = false;
                p.wear(w.day);
                p.heard();
                continue;
            }
            Vec3 at = at("guest." + i, null);
            if (at != null) {
                p.dressedUp = true;
                p.wear(w.evening);
                p.moveTo(at.x, at.y, at.z, yaw("guest." + i), 0);
                p.stay(1500);
                p.feel(com.slowburn.person.Mood.HAPPY);
                p.act("", 0);
            }
            i++;
        }
    }

    /** Anybody who's been lost is found again, and nobody is there twice. */
    void count(ServerLevel level) {
        if (!this.built || !level.isLoaded(this.middle) || level.players().stream().noneMatch(p -> p.distanceToSqr(this.middle.getCenter()) < 3600 || covers(p.getX(), p.getZ()))) {
            return;
        }
        Vec3 plaza = at("plaza", null);
        // whoever is in the part that isn't there just now isn't lost
        if (plaza != null && !level.isLoaded(BlockPos.containing(plaza))) {
            return;
        }
        for (Who w : Who.values()) {
            List<Person> l = new ArrayList<>();
            for (net.minecraft.world.entity.Entity e : level.getAllEntities()) {
                if (e instanceof Person p && p.who() == w && p.isAlive()) {
                    l.add(p);
                }
            }
            for (int i = 1; i < l.size(); i++) {
                l.get(i).discard();
            }
            if (l.isEmpty()) {
                Vec3 at = at(w.id() + ".work", null);
                Person p = Reg.PERSON.get().create(level);
                p.be(w);
                UUID wed = com.slowburn.love.Hearts.of(level.getServer()).wedTo(w);
                Player spouse = wed == null ? null : level.getPlayerByUUID(wed);
                if (wed != null && spouse == null) {
                    // they've gone somewhere with the one they're married to, or are waiting where that one is
                    continue;
                }
                p.live(spouse);
                p.moveTo(at.x, at.y, at.z, 0, 0);
                level.addFreshEntity(p);
            }
        }
    }

    // ------------------------------------------------------------------ keeping it

    static Town load(CompoundTag t) {
        Town w = new Town();
        if (t.contains("x")) {
            w.middle = new BlockPos(t.getInt("x"), t.getInt("y"), t.getInt("z"));
            w.built = t.getBoolean("built");
            w.city = t.getBoolean("city");
            w.growing = t.getBoolean("growing");
            CompoundTag s = t.getCompound("spots");
            for (String k : s.getAllKeys()) {
                int[] a = s.getIntArray(k);
                w.spots.put(k, new float[] { a[0] / 100f, a[1] / 100f, a[2] / 100f, a[3] / 100f });
            }
        }
        return w;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        if (this.middle != null) {
            t.putInt("x", this.middle.getX());
            t.putInt("y", this.middle.getY());
            t.putInt("z", this.middle.getZ());
            t.putBoolean("built", this.built);
            t.putBoolean("city", this.city);
            t.putBoolean("growing", this.growing);
            CompoundTag s = new CompoundTag();
            this.spots.forEach((k, a) -> s.putIntArray(k, new int[] { Math.round(a[0] * 100), Math.round(a[1] * 100), Math.round(a[2] * 100), Math.round(a[3] * 100) }));
            t.put("spots", s);
        }
        return t;
    }
}
