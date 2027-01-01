package com.slowburn.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;

import java.util.LinkedHashMap;
import java.util.Map;

/** The town, drawn before it's built: which block goes where, and where everybody has their places. Its middle is 0, 0 and the ground is at 0. */
final class Draw {
    static final int WEST = -46, EAST = 48, NORTH = -46, SOUTH = 56, HIGH = 26;

    record Spot(float x, float y, float z, float yaw) {
    }

    final Map<Long, BlockState> blocks = new LinkedHashMap<>();
    final Map<String, Spot> spots = new LinkedHashMap<>();
    private final RandomSource r;
    // where the pen is: moved somewhere and turned round
    private int ox, oy, oz;
    private Rotation turn = Rotation.NONE;

    private static final BlockState AIR = Blocks.AIR.defaultBlockState(), GRASS = Blocks.GRASS_BLOCK.defaultBlockState();

    Draw(RandomSource r) {
        this.r = r;
    }

    void at(int x, int y, int z, Rotation t) {
        this.ox = x;
        this.oy = y;
        this.oz = z;
        this.turn = t;
    }

    void put(int x, int y, int z, BlockState s) {
        BlockPos p = new BlockPos(x, y, z).rotate(this.turn);
        this.blocks.put(BlockPos.asLong(this.ox + p.getX(), this.oy + y, this.oz + p.getZ()), s.rotate(this.turn));
    }

    void put(int x, int y, int z, Block b) {
        put(x, y, z, b.defaultBlockState());
    }

    void box(int x0, int y0, int z0, int x1, int y1, int z1, Block b) {
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    put(x, y, z, b);
                }
            }
        }
    }

    /** A place somebody stands or sits, facing this way (0 is +z, before turning). */
    void spot(String name, float x, float y, float z, float yaw) {
        float c = x, d = z, t = yaw;
        switch (this.turn) {
            case CLOCKWISE_90 -> {
                c = -z;
                d = x;
                t += 90;
            }
            case CLOCKWISE_180 -> {
                c = -x;
                d = -z;
                t += 180;
            }
            case COUNTERCLOCKWISE_90 -> {
                c = z;
                d = -x;
                t -= 90;
            }
            default -> {
            }
        }
        this.spots.put(name, new Spot(this.ox + c + 0.5f, this.oy + y, this.oz + d + 0.5f, net.minecraft.util.Mth.wrapDegrees(t)));
    }

    // ------------------------------------------------------------------ pieces

    static BlockState stair(Block b, Direction up, boolean over) {
        return b.defaultBlockState().setValue(StairBlock.FACING, up).setValue(StairBlock.HALF, over ? Half.TOP : Half.BOTTOM);
    }

    static BlockState log(Block b, Direction.Axis a) {
        return b.defaultBlockState().setValue(RotatedPillarBlock.AXIS, a);
    }

    private static BlockState hung() {
        return Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
    }

    void door(int x, int y, int z, Direction f, Block b) {
        BlockState s = b.defaultBlockState().setValue(DoorBlock.FACING, f);
        put(x, y, z, s.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        put(x, y + 1, z, s.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    /** The head is where it's put, and the foot is behind it in this direction. */
    void bed(int x, int y, int z, Direction head, Block b) {
        BlockState s = b.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, head);
        put(x, y, z, s.setValue(BedBlock.PART, BedPart.HEAD));
        put(x - head.getStepX(), y, z - head.getStepZ(), s.setValue(BedBlock.PART, BedPart.FOOT));
    }

    void facing(int x, int y, int z, Block b, Direction f) {
        put(x, y, z, b.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, f));
    }

    void table(int x, int y, int z) {
        put(x, y, z, Blocks.SPRUCE_FENCE);
        put(x, y + 1, z, Blocks.WHITE_CARPET);
    }

    /** What a house is made of. */
    record Look(Block wall, Block frame, Block roof, Block roofBlock, Block floor, Block foot, Block door, Block shutter) {
    }

    /** A house with its front at z = 0, its door in the middle, and a steep roof whose end looks at the street. */
    void house(int w, int d, int h, Look k, boolean chimney) {
        int m = w / 2;
        box(-m, 0, 0, m, 0, d - 1, k.floor);
        box(-m, 1, 0, m, h + m + 2, d - 1, Blocks.AIR);
        for (int y = 1; y <= h; y++) {
            for (int x = -m; x <= m; x++) {
                for (int z = 0; z < d; z++) {
                    boolean ex = x == -m || x == m, ez = z == 0 || z == d - 1;
                    if (ex || ez) {
                        put(x, y, z, ex && ez ? log(k.frame, Direction.Axis.Y) : y == 1 ? k.foot.defaultBlockState() : y == h ? log(k.frame, ez ? Direction.Axis.X : Direction.Axis.Z) : k.wall.defaultBlockState());
                    }
                }
            }
        }
        for (int x = -m + 2; x <= m - 2; x += 2) {
            if (Math.abs(x) > 1) {
                window(x, 2, 0);
                window(x, 2, d - 1);
            }
        }
        for (int z = 2; z < d - 2; z += 3) {
            window(-m, 2, z);
            window(m, 2, z);
        }
        // the roof, a step wider than the walls all round
        for (int i = 0; i <= m + 1; i++) {
            for (int z = -1; z <= d; z++) {
                boolean edge = z == -1 || z == d;
                if (i <= m) {
                    put(-m - 1 + i, h + i, z, stair(k.roof, Direction.EAST, false));
                    put(m + 1 - i, h + i, z, stair(k.roof, Direction.WEST, false));
                    if (edge && i > 0) {
                        put(-m - 1 + i, h + i - 1, z, stair(k.roof, Direction.WEST, true));
                        put(m + 1 - i, h + i - 1, z, stair(k.roof, Direction.EAST, true));
                    }
                } else {
                    put(0, h + i, z, k.roofBlock);
                }
            }
            if (i > 0) {
                for (int x = -m - 1 + i; x <= m + 1 - i; x++) {
                    boolean in = x > -m - 1 + i && x < m + 1 - i;
                    if (in) {
                        put(x, h + i, 0, i == 2 && x == 0 && m > 3 ? Blocks.GLASS_PANE : k.wall);
                        put(x, h + i, d - 1, k.wall);
                    }
                }
            }
        }
        door(0, 1, 0, Direction.SOUTH, k.door);
        put(-1, 3, -1, stair(k.roof, Direction.SOUTH, true));
        put(0, 3, -1, stair(k.roof, Direction.SOUTH, true));
        put(1, 3, -1, stair(k.roof, Direction.SOUTH, true));
        put(0, h, 1, hung());
        put(0, h, d - 3, hung());
        if (chimney) {
            box(m - 1, 1, d - 2, m - 1, h + 5, d - 2, Blocks.BRICKS);
            put(m - 1, h + 6, d - 2, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
        }
    }

    private void window(int x, int y, int z) {
        put(x, y, z, Blocks.GLASS_PANE);
        put(x, y + 1, z, Blocks.GLASS_PANE);
    }

    void tree(int x, int z, int h, Block log, Block leaves, int fat) {
        BlockState l = leaves.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int y = h - 2; y <= h + 2; y++) {
            float rad = fat + 0.6f - Math.abs(y - h) * 0.75f;
            for (int i = -fat; i <= fat; i++) {
                for (int k = -fat; k <= fat; k++) {
                    if (i * i + k * k <= rad * rad && !(i * i + k * k > rad * rad - 1.4f && this.r.nextInt(3) == 0)) {
                        put(x + i, y, z + k, l);
                    }
                }
            }
        }
        for (int y = 1; y <= h; y++) {
            put(x, y, z, log);
        }
    }

    private void bench(int x, int y, int z, Direction back, int long_) {
        for (int i = 0; i < long_; i++) {
            boolean ew = back.getAxis() == Direction.Axis.Z;
            put(x + (ew ? i : 0), y, z + (ew ? 0 : i), stair(Blocks.SPRUCE_STAIRS, back, false));
        }
    }

    private void lamp(int x, int z, int h) {
        put(x, 1, z, Blocks.COBBLESTONE_WALL);
        for (int y = 2; y <= h; y++) {
            put(x, y, z, Blocks.DARK_OAK_FENCE);
        }
        put(x, h + 1, z, Blocks.LANTERN);
    }

    private void path(int x0, int z0, int x1, int z1, int wide) {
        int n = Math.max(Math.abs(x1 - x0), Math.abs(z1 - z0));
        for (int i = 0; i <= n; i++) {
            int x = Math.round(x0 + (x1 - x0) * i / (float) n), z = Math.round(z0 + (z1 - z0) * i / (float) n);
            for (int a = 0; a < wide; a++) {
                for (int b = 0; b < wide; b++) {
                    Block k = switch (this.r.nextInt(7)) {
                        case 0 -> Blocks.COBBLESTONE;
                        case 1, 2 -> Blocks.STONE_BRICKS;
                        case 3 -> Blocks.ANDESITE;
                        default -> Blocks.DIRT_PATH;
                    };
                    put(x + a - wide / 2, 0, z + b - wide / 2, k);
                }
            }
        }
    }

    // ------------------------------------------------------------------ the town itself

    static final Look PLASTER = new Look(Blocks.WHITE_TERRACOTTA, Blocks.STRIPPED_SPRUCE_LOG, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.STONE_BRICKS, Blocks.SPRUCE_DOOR, Blocks.SPRUCE_TRAPDOOR);
    static final Look PINK = new Look(Blocks.PINK_TERRACOTTA, Blocks.STRIPPED_OAK_LOG, Blocks.BRICK_STAIRS, Blocks.BRICKS, Blocks.OAK_PLANKS, Blocks.STONE_BRICKS, Blocks.OAK_DOOR, Blocks.OAK_TRAPDOOR);
    static final Look BLUE = new Look(Blocks.LIGHT_BLUE_TERRACOTTA, Blocks.STRIPPED_BIRCH_LOG, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILES, Blocks.BIRCH_PLANKS, Blocks.STONE_BRICKS, Blocks.BIRCH_DOOR, Blocks.BIRCH_TRAPDOOR);
    static final Look STONE = new Look(Blocks.STONE_BRICKS, Blocks.DARK_OAK_LOG, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILES, Blocks.DARK_OAK_PLANKS, Blocks.COBBLESTONE, Blocks.DARK_OAK_DOOR, Blocks.DARK_OAK_TRAPDOOR);
    static final Look BRICK = new Look(Blocks.BRICKS, Blocks.DARK_OAK_LOG, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.STONE_BRICKS, Blocks.DARK_OAK_DOOR, Blocks.DARK_OAK_TRAPDOOR);
    static final Look GOLD = new Look(Blocks.YELLOW_TERRACOTTA, Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_PLANKS, Blocks.OAK_PLANKS, Blocks.STONE_BRICKS, Blocks.SPRUCE_DOOR, Blocks.SPRUCE_TRAPDOOR);

    void town() {
        at(0, 0, 0, Rotation.NONE);
        ways();
        square();
        tavern();
        bakery();
        clinic();
        smithy();
        watch();
        books();
        manor();
        cottage();
        harbour();
        lighthouse();
        hill();
        garden();
        meadow();
        // nothing grows on a floor or a path
        for (Map.Entry<Long, BlockState> e : new java.util.ArrayList<>(this.blocks.entrySet())) {
            long k = e.getKey(), up = BlockPos.asLong(BlockPos.getX(k), BlockPos.getY(k) + 1, BlockPos.getZ(k));
            if (BlockPos.getY(k) == 0 && !e.getValue().is(Blocks.GRASS_BLOCK) && !this.blocks.containsKey(up)) {
                this.blocks.put(up, AIR);
            }
        }
    }

    private void ways() {
        path(0, 12, 0, 27, 3);
        path(-13, 5, -32, 5, 3);
        path(12, -3, 28, 11, 3);
        path(28, 11, 33, 6, 3);
        path(11, -9, 25, -27, 3);
        path(-26, 27, 26, 27, 3);
        path(-30, 6, -33, 18, 2);
        int[][] l = { { -22, 8 }, { -30, 3 }, { 2, 18 }, { -2, 24 }, { 14, -13 - 4 }, { 21, -20 }, { 24, 12 }, { 15, 25 }, { -18, 25 } };
        for (int[] a : l) {
            lamp(a[0], a[1], 3);
        }
    }

    private void square() {
        for (int x = -12; x <= 12; x++) {
            for (int z = -13; z <= 13; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d > 12.8) {
                    continue;
                }
                Block b = d < 5.4 ? ((x + z & 1) == 0 ? Blocks.POLISHED_DIORITE : Blocks.POLISHED_ANDESITE) : d < 6.4 ? Blocks.CHISELED_STONE_BRICKS : this.r.nextInt(5) == 0 ? Blocks.CRACKED_STONE_BRICKS : this.r.nextInt(4) == 0 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS;
                put(x, 0, z, b);
            }
        }
        // lights on strings, from eight posts to the middle
        for (int i = 0; i < 8; i++) {
            double a = (i + 0.5) * Math.PI / 4;
            int x = (int) Math.round(Math.cos(a) * 10), z = (int) Math.round(Math.sin(a) * 10);
            for (int y = 1; y <= 6; y++) {
                put(x, y, z, Blocks.STRIPPED_DARK_OAK_LOG);
            }
            put(x, 7, z, Blocks.LANTERN);
            double b = (i + 1.5) * Math.PI / 4;
            string(x, z, (int) Math.round(Math.cos(b) * 10), (int) Math.round(Math.sin(b) * 10));
            if (i % 2 == 0) {
                string(x, z, 0, 0);
            }
        }
        // the fountain
        for (int x = -2; x <= 2; x++) {
            for (int z = 7; z <= 11; z++) {
                boolean e = Math.abs(x) == 2 || z == 7 || z == 11;
                if (Math.abs(x) == 2 && (z == 7 || z == 11)) {
                    continue;
                }
                put(x, 0, z, Blocks.STONE_BRICKS);
                put(x, 1, z, e ? Blocks.STONE_BRICK_SLAB : Blocks.WATER);
            }
        }
        put(0, 1, 9, Blocks.CHISELED_STONE_BRICKS);
        put(0, 2, 9, Blocks.STONE_BRICK_WALL);
        put(0, 3, 9, Blocks.SEA_LANTERN);
        bench(-1, 1, -8, Direction.NORTH, 3);
        bench(-9, 1, -1, Direction.WEST, 3);
        bench(9, 1, -1, Direction.EAST, 3);
        for (int[] p : new int[][] { { -8, 7 }, { 8, 7 }, { -8, -7 }, { 8, -7 } }) {
            put(p[0], 1, p[1], Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        }
        spot("square", 0, 1, 0, 0);
        spot("bench", 9, 1, 0, 90);
        float[][] s = { { -4, 6 }, { 5, 5 }, { -6, -3 }, { 6, -4 }, { -3, -6 }, { 3, -6 }, { -7, 3 }, { 7, 2 }, { 0, 6 }, { -6, 6 } };
        for (int i = 0; i < 10; i++) {
            spot("square." + i, s[i][0], 1, s[i][1], (float) Math.toDegrees(Math.atan2(s[i][0], -s[i][1])));
        }
    }

    private void string(int x0, int z0, int x1, int z1) {
        int n = Math.max(Math.abs(x1 - x0), Math.abs(z1 - z0));
        boolean ew = Math.abs(x1 - x0) >= Math.abs(z1 - z0);
        for (int i = 1; i < n; i++) {
            int x = Math.round(x0 + (x1 - x0) * i / (float) n), z = Math.round(z0 + (z1 - z0) * i / (float) n);
            put(x, 6, z, Blocks.CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, ew ? Direction.Axis.X : Direction.Axis.Z));
            if (i % 3 == 1) {
                put(x, 5, z, hung());
            }
        }
    }

    private void tavern() {
        at(0, 0, -19, Rotation.CLOCKWISE_180);
        house(15, 12, 5, BRICK, true);
        // the bar along one side, a stage at the end, tables between them
        for (int z = 3; z <= 8; z++) {
            put(-5, 1, z, Blocks.SPRUCE_PLANKS);
            put(-5, 2, z, z % 3 == 0 ? Blocks.CANDLE : Blocks.AIR);
        }
        for (int z = 3; z <= 8; z++) {
            put(-7 + 1, 1, z, z % 2 == 0 ? Blocks.BARREL : Blocks.AIR);
            put(-6, 3, z, Blocks.BOOKSHELF);
        }
        box(-2, 1, 9, 4, 1, 10, Blocks.DARK_OAK_SLAB);
        put(-2, 2, 10, Blocks.NOTE_BLOCK);
        put(4, 2, 10, Blocks.JUKEBOX);
        for (int[] t : new int[][] { { -1, 4 }, { 3, 3 }, { 3, 6 }, { -1, 7 } }) {
            table(t[0], 1, t[1]);
            put(t[0] - 1, 1, t[1], stair(Blocks.SPRUCE_STAIRS, Direction.WEST, false));
            put(t[0] + 1, 1, t[1], stair(Blocks.SPRUCE_STAIRS, Direction.EAST, false));
        }
        put(5, 1, 9, Blocks.AIR);
        bed(6 - 1, 1, 8, Direction.SOUTH, Blocks.RED_BED);
        put(2, 5, 5, hung());
        put(-3, 5, 6, hung());
        spot("tavern", 1, 1, 5, 0);
        spot("juno.work", 1, 1.5f, 9, 180);
        spot("juno.evening", 1, 1.5f, 9, 180);
        spot("juno.home", 4, 1, 8, 180);
        spot("raf.evening", 5, 1, 4, 90);
        // tables outside, with candles
        for (int x : new int[] { -5, 5 }) {
            put(x, 1, -4, Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP));
            put(x, 2, -4, Blocks.CANDLE.defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.LIT, true));
            put(x - 1, 1, -4, stair(Blocks.SPRUCE_STAIRS, Direction.WEST, false));
            put(x + 1, 1, -4, stair(Blocks.SPRUCE_STAIRS, Direction.EAST, false));
        }
        box(-7, 0, -5, 7, 0, -1, Blocks.SPRUCE_PLANKS);
        for (int x : new int[] { -7, 7 }) {
            put(x, 1, -5, Blocks.SPRUCE_FENCE);
            put(x, 2, -5, Blocks.LANTERN);
            put(x, 1, -3, Blocks.POTTED_ALLIUM);
        }
        spot("terrace", -3, 1, -3, 90);
        spot("raf.work", 8.6f, 1, 3, -90);
        spot("raf.home", 5, 1, 6, 90);
        // a doorway too narrow for two
        box(9, 1, 5, 11, 3, 5, Blocks.BRICKS);
        box(9, 1, 3, 9, 3, 4, Blocks.BRICKS);
        box(11, 1, 3, 11, 3, 4, Blocks.BRICKS);
        box(9, 4, 3, 11, 4, 5, Blocks.BRICK_SLAB);
        box(10, 1, 3, 10, 3, 4, Blocks.AIR);
        box(9, 0, 1, 11, 0, 4, Blocks.STONE_BRICKS);
        spot("doorway", 10, 1, 3, 180);
        at(0, 0, 0, Rotation.NONE);
    }

    private void bakery() {
        at(16, 0, -10, Rotation.COUNTERCLOCKWISE_90);
        house(9, 9, 4, PINK, true);
        for (int x = -2; x <= 2; x++) {
            put(x, 1, 3, x == 0 ? Blocks.AIR : Blocks.OAK_PLANKS);
        }
        put(-2, 2, 3, Blocks.CAKE);
        put(2, 2, 3, Blocks.CAKE);
        facing(-1, 1, 7, Blocks.SMOKER, Direction.NORTH);
        facing(0, 1, 7, Blocks.FURNACE, Direction.NORTH);
        put(-3, 1, 6, Blocks.CRAFTING_TABLE);
        put(-3, 1, 5, Blocks.BARREL);
        put(-3, 1, 7, Blocks.HAY_BLOCK);
        put(1, 1, 7, Blocks.CAULDRON);
        bed(2, 1, 6, Direction.SOUTH, Blocks.ORANGE_BED);
        put(1, 1, 5, Blocks.POTTED_POPPY);
        spot("bakery", 0, 1, 2, 180);
        spot("mira.work", -1, 1, 5, -90 + 180);
        spot("mira.home", 0, 1, 5, 180);
        spot("mira.evening", 0, 1, -3, 180);
        put(-3, 1, -1, Blocks.POTTED_PINK_TULIP);
        put(3, 1, -1, Blocks.POTTED_ORANGE_TULIP);
        at(0, 0, 0, Rotation.NONE);
    }

    private void clinic() {
        at(16, 0, 4, Rotation.COUNTERCLOCKWISE_90);
        house(9, 9, 4, BLUE, false);
        bed(-2, 1, 7, Direction.SOUTH, Blocks.WHITE_BED);
        bed(-2, 1, 4, Direction.SOUTH, Blocks.WHITE_BED);
        put(2, 1, 3, Blocks.SPRUCE_PLANKS);
        put(3, 1, 3, Blocks.SPRUCE_PLANKS);
        put(2, 2, 3, Blocks.CANDLE);
        put(3, 1, 6, Blocks.BREWING_STAND);
        put(3, 1, 7, Blocks.CAULDRON);
        put(1, 1, 7, Blocks.BOOKSHELF);
        put(2, 1, 7, Blocks.BOOKSHELF);
        put(1, 2, 7, Blocks.POTTED_LILY_OF_THE_VALLEY);
        spot("clinic", 0, 1, 2, 180);
        spot("isla.work", 2, 1, 4, 180);
        spot("isla.home", 0, 1, 6, 180);
        spot("isla.evening", -2, 1, -3, 180);
        at(0, 0, 0, Rotation.NONE);
    }

    private void smithy() {
        at(15, 0, 18, Rotation.COUNTERCLOCKWISE_90);
        house(9, 8, 4, STONE, true);
        // the front stands open
        box(-3, 1, 0, 3, 3, 0, Blocks.AIR);
        box(-3, 0, 0, 3, 0, 4, Blocks.STONE_BRICKS);
        put(0, 1, 2, Blocks.ANVIL);
        put(-2, 1, 4, Blocks.BLAST_FURNACE);
        put(-3, 1, 4, Blocks.LAVA_CAULDRON);
        put(-2, 1, 2, Blocks.CAULDRON);
        put(2, 1, 4, Blocks.GRINDSTONE);
        put(3, 1, 4, Blocks.SMITHING_TABLE);
        bed(-3, 1, 6, Direction.WEST, Blocks.GRAY_BED);
        spot("smithy", 0, 1, -1, 180);
        spot("dev.work", 0, 1, 3, 180);
        spot("dev.home", 0, 1, 5, 180);
        spot("dev.evening", 3, 1, -3, 180);
        at(0, 0, 0, Rotation.NONE);
    }

    private void watch() {
        at(-16, 0, -4, Rotation.CLOCKWISE_90);
        house(9, 9, 4, STONE, false);
        put(-3, 1, 6, Blocks.TARGET);
        put(3, 1, 3, Blocks.CHEST);
        table(2, 1, 5);
        bed(-2, 1, 3, Direction.WEST, Blocks.RED_BED);
        spot("watch", 0, 1, 2, 180);
        spot("nadia.home", 0, 1, 5, 180);
        // the tower behind it, with stairs winding up to the top
        int cz = 12;
        for (int y = 1; y <= 14; y++) {
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    boolean e = Math.abs(x) == 3 || Math.abs(z) == 3;
                    put(x, y, cz + z, e ? y % 5 == 0 ? Blocks.CHISELED_STONE_BRICKS : y > 3 && y % 4 == 2 && (x == 0 || z == 0) ? Blocks.AIR : Blocks.STONE_BRICKS : Blocks.AIR);
                }
            }
        }
        box(-3, 0, cz - 3, 3, 0, cz + 3, Blocks.COBBLESTONE);
        int[][] ring = { { -2, -2 }, { -1, -2 }, { 0, -2 }, { 1, -2 }, { 2, -2 }, { 2, -1 }, { 2, 0 }, { 2, 1 }, { 2, 2 }, { 1, 2 }, { 0, 2 }, { -1, 2 }, { -2, 2 }, { -2, 1 }, { -2, 0 }, { -2, -1 } };
        for (int i = 0; i < 28; i++) {
            int[] p = ring[i % 16];
            put(p[0], 1 + i / 2, cz + p[1], i % 2 == 0 ? Blocks.STONE_BRICK_SLAB : Blocks.STONE_BRICKS);
        }
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                boolean e = Math.abs(x) == 4 || Math.abs(z) == 4;
                boolean hole = !e && (x == -1 || x == 0 || x == 1) && z == 2 || x == 2 && z >= 0 && z <= 2;
                if (!hole) {
                    put(x, 15, cz + z, Blocks.SPRUCE_PLANKS);
                }
                if (e) {
                    put(x, 16, cz + z, (x + z & 1) == 0 ? Blocks.STONE_BRICKS : Blocks.STONE_BRICK_WALL);
                }
            }
        }
        for (int[] p : new int[][] { { -4, -4 }, { 4, -4 }, { -4, 4 }, { 4, 4 } }) {
            put(p[0], 17, cz + p[1], Blocks.LANTERN);
        }
        put(-3, 1, cz, Blocks.AIR);
        put(-3, 2, cz, Blocks.AIR);
        put(0, 1, cz - 3, Blocks.AIR);
        put(0, 2, cz - 3, Blocks.AIR);
        put(0, 1, 8, Blocks.AIR);
        put(0, 2, 8, Blocks.AIR);
        spot("rooftop", -2, 16, cz - 2, 180);
        spot("nadia.work", 2, 1, -3, 180);
        spot("nadia.evening", -2, 16, cz - 3, 180);
        at(0, 0, 0, Rotation.NONE);
    }

    private void books() {
        at(-16, 0, 14, Rotation.CLOCKWISE_90);
        house(9, 9, 4, GOLD, true);
        for (int y = 1; y <= 3; y++) {
            for (int x = -3; x <= 1; x++) {
                put(x, y, 7, Blocks.BOOKSHELF);
            }
            for (int z = 3; z <= 6; z += 3) {
                put(-3, y, z, Blocks.BOOKSHELF);
                put(-2, y, z, y == 3 ? Blocks.AIR : Blocks.BOOKSHELF);
            }
        }
        put(1, 1, 3, Blocks.LECTERN);
        put(3, 1, 4, stair(Blocks.OAK_STAIRS, Direction.EAST, false));
        put(3, 1, 3, Blocks.POTTED_FERN);
        put(0, 1, 4, Blocks.ORANGE_CARPET);
        put(1, 1, 4, Blocks.ORANGE_CARPET);
        put(0, 1, 5, Blocks.ORANGE_CARPET);
        put(1, 1, 5, Blocks.ORANGE_CARPET);
        spot("bookshop", 0, 1, 2, 180);
        spot("oren.work", 1, 1, 5, 180);
        spot("oren.home", 0, 1, 5, 180);
        spot("oren.evening", 2, 1, -3, 180);
        at(0, 0, 0, Rotation.NONE);
    }

    private void manor() {
        at(-17, 0, -21, Rotation.CLOCKWISE_90);
        house(13, 11, 6, STONE, true);
        box(-2, 1, 3, 2, 1, 7, Blocks.BLACK_CARPET);
        for (int y = 1; y <= 4; y++) {
            for (int z = 2; z <= 8; z++) {
                put(-5, y, z, z % 3 == 2 ? Blocks.DARK_OAK_LOG : Blocks.BOOKSHELF);
            }
        }
        put(0, 1, 8, Blocks.DARK_OAK_PLANKS);
        put(1, 1, 8, Blocks.DARK_OAK_PLANKS);
        put(-1, 1, 8, Blocks.DARK_OAK_PLANKS);
        put(1, 2, 8, Blocks.CANDLE);
        put(0, 1, 9, stair(Blocks.DARK_OAK_STAIRS, Direction.SOUTH, false));
        bed(4, 1, 8, Direction.SOUTH, Blocks.BLACK_BED);
        put(4, 1, 3, Blocks.JUKEBOX);
        put(0, 6, 5, hung());
        spot("manor", 0, 1, 3, 180);
        spot("cass.work", 0, 1, 7, 180);
        spot("cass.home", 3, 1, 6, 180);
        for (int z = -3; z <= -1; z += 2) {
            put(-3, 1, z, Blocks.DARK_OAK_FENCE);
            put(3, 1, z, Blocks.DARK_OAK_FENCE);
        }
        spot("cass.evening", 2, 1, -3, 180);
        at(0, 0, 0, Rotation.NONE);
    }

    private void cottage() {
        at(-34, 0, 5, Rotation.CLOCKWISE_90);
        house(9, 9, 4, PLASTER, true);
        // a kitchen on the left, a fire to sit by on the right
        facing(-3, 1, 7, Blocks.FURNACE, Direction.NORTH);
        put(-2, 1, 7, Blocks.CRAFTING_TABLE);
        put(-1, 1, 7, Blocks.CAULDRON);
        put(-3, 1, 5, Blocks.BARREL);
        put(-3, 1, 6, Blocks.CHEST.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.EAST));
        box(1, 1, 7, 3, 3, 7, Blocks.BRICKS);
        put(2, 1, 7, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
        put(2, 2, 7, Blocks.AIR);
        box(1, 1, 4, 3, 1, 5, Blocks.RED_CARPET);
        bed(-3, 1, 2, Direction.WEST, Blocks.PINK_BED);
        put(-3, 1, 3, Blocks.POTTED_POPPY);
        table(-1, 1, 4);
        put(-2, 1, 4, stair(Blocks.OAK_STAIRS, Direction.WEST, false));
        spot("cottage", 0, 1, 2, 180);
        spot("fire", 2, 1.1f, 4, 180);
        spot("kitchen", -1, 1, 5.6f, 180);
        spot("doorstep", 0, 1, -2, 180);
        for (int x = -6; x <= 6; x++) {
            if (Math.abs(x) > 1) {
                put(x, 1, -4, this.r.nextInt(3) == 0 ? Blocks.ROSE_BUSH.defaultBlockState() : Blocks.OAK_FENCE.defaultBlockState());
                if (this.blocks.get(key(x, 1, -4)) != null && this.r.nextInt(2) == 0) {
                    put(x, 1, -3, FLOWERS[this.r.nextInt(FLOWERS.length)]);
                }
                put(x, 1, -4, Blocks.OAK_FENCE);
            }
        }
        at(0, 0, 0, Rotation.NONE);
        tree(-43, -4, 6, Blocks.OAK_LOG, Blocks.OAK_LEAVES, 3);
    }

    private long key(int x, int y, int z) {
        BlockPos p = new BlockPos(x, y, z).rotate(this.turn);
        return BlockPos.asLong(this.ox + p.getX(), this.oy + y, this.oz + p.getZ());
    }

    private static final Block[] FLOWERS = { Blocks.POPPY, Blocks.DANDELION, Blocks.ALLIUM, Blocks.AZURE_BLUET, Blocks.RED_TULIP, Blocks.PINK_TULIP, Blocks.OXEYE_DAISY, Blocks.CORNFLOWER, Blocks.LILY_OF_THE_VALLEY };

    private void harbour() {
        for (int x = -28; x <= 30; x++) {
            for (int z = 29; z <= 56; z++) {
                double e = Math.min(Math.min(Math.min(x + 29, 31 - x), z - 28), 58 - z) + Math.sin(x * 0.7) * 0.8;
                if (z >= 55) {
                    // a bar of sand between the bay and whatever's beyond it
                    put(x, 0, z, Blocks.SAND);
                    put(x, -1, z, Blocks.SAND);
                    put(x, -2, z, Blocks.STONE);
                    continue;
                }
                int deep = e < 1.2 ? 1 : e < 3 ? 2 : e < 6 ? 3 : 5;
                for (int y = 0; y > -deep; y--) {
                    put(x, y, z, Blocks.WATER);
                }
                put(x, -deep, z, this.r.nextInt(4) == 0 ? Blocks.GRAVEL : Blocks.SAND);
                put(x, -deep - 1, z, Blocks.SAND);
            }
        }
        for (int x = -28; x <= 28; x++) {
            put(x, 0, 28, Blocks.STONE_BRICKS);
        }
        // the pier
        box(-1, 0, 28, 1, 0, 43, Blocks.SPRUCE_PLANKS);
        box(-4, 0, 42, 4, 0, 45, Blocks.SPRUCE_PLANKS);
        for (int z = 30; z <= 44; z += 4) {
            for (int x : new int[] { -2, 2 }) {
                box(x, -4, z, x, 1, z, Blocks.SPRUCE_LOG);
                if (z % 8 == 6) {
                    put(x, 2, z, Blocks.LANTERN);
                }
            }
        }
        for (int[] p : new int[][] { { -5, 42 }, { 5, 42 }, { -5, 45 }, { 5, 45 } }) {
            box(p[0], -4, p[1], p[0], 1, p[1], Blocks.SPRUCE_LOG);
            put(p[0], 2, p[1], Blocks.LANTERN);
        }
        put(3, 1, 43, Blocks.BARREL);
        spot("pier", 0, 1, 44, 90);
        spot("theo.work", -3, 1, 44.6f, 0);
        spot("theo.evening", 2, 1, 28, 0);
        // Theo's boathouse stands in the water
        at(-14, 0, 29, Rotation.NONE);
        for (int[] p : new int[][] { { -3, 0 }, { 3, 0 }, { -3, 6 }, { 3, 6 } }) {
            box(p[0], -5, p[1], p[0], 0, p[1], Blocks.SPRUCE_LOG);
        }
        house(7, 7, 4, GOLD, false);
        bed(-2, 1, 4, Direction.SOUTH, Blocks.BLUE_BED);
        put(2, 1, 5, Blocks.BARREL);
        put(2, 1, 4, Blocks.CHEST);
        put(-2, 1, 1, Blocks.LOOM);
        spot("theo.home", 0, 1, 4, 180);
        at(0, 0, 0, Rotation.NONE);
    }

    private void lighthouse() {
        for (int z = 28; z <= 42; z++) {
            for (int x = 22; x <= 25; x++) {
                box(x, -5, z, x, 0, z, this.r.nextInt(3) == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE);
            }
        }
        at(23, 0, 46, Rotation.NONE);
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                if (x * x + z * z <= 38) {
                    box(x, -6, z, x, 0, z, Blocks.STONE);
                    put(x, 0, z, this.r.nextInt(3) == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.GRASS_BLOCK);
                }
            }
        }
        for (int y = 1; y <= 17; y++) {
            float rad = 4.3f - y * 0.09f;
            for (int x = -5; x <= 5; x++) {
                for (int z = -5; z <= 5; z++) {
                    double d = Math.sqrt(x * x + z * z);
                    if (d <= rad) {
                        put(x, y, z, d > rad - 1.15 ? (y / 4 % 2 == 0 ? Blocks.WHITE_CONCRETE : Blocks.LIGHT_BLUE_CONCRETE) : Blocks.AIR);
                    }
                }
            }
        }
        for (int y = 1; y <= 17; y++) {
            put(-1, y, 2, Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, Direction.NORTH));
        }
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d <= 4.4 && !(x == -1 && z == 2)) {
                    put(x, 18, z, Blocks.SPRUCE_PLANKS);
                    if (d > 3.5) {
                        put(x, 19, z, Blocks.IRON_BARS);
                    }
                }
                if (d <= 2.4) {
                    put(x, 22, z, Blocks.LIGHT_BLUE_CONCRETE);
                    if (d <= 1.3) {
                        put(x, 23, z, Blocks.LIGHT_BLUE_CONCRETE);
                    }
                }
            }
        }
        for (int[] p : new int[][] { { -2, -1 }, { 2, -1 }, { -2, 1 }, { 2, 1 } }) {
            box(p[0], 19, p[1], p[0], 21, p[1], Blocks.GLASS);
        }
        box(0, 19, 0, 0, 20, 0, Blocks.SEA_LANTERN);
        door(0, 1, -4, Direction.SOUTH, Blocks.SPRUCE_DOOR);
        // the wall's thick, and heads have to get through it as well
        box(0, 1, -3, 0, 2, -3, Blocks.AIR);
        bed(1, 1, 0, Direction.EAST, Blocks.LIGHT_BLUE_BED);
        put(-2, 1, -1, Blocks.POTTED_BLUE_ORCHID);
        spot("lighthouse", 0, 1, -5, 180);
        spot("wren.work", -5, 1, 1, 90);
        spot("wren.evening", -5, 1, 1, 90);
        spot("wren.home", 0, 1, -1, 180);
        at(0, 0, 0, Rotation.NONE);
    }

    static final int HX = 34, HZ = -31;

    /** How high the ground is over the town's own level. */
    static int rise(int x, int z) {
        double d = Math.sqrt((x - HX) * (x - HX) + (z - HZ) * (z - HZ));
        return d > 15 ? 0 : (int) Math.round(7.4 * (0.5 + 0.5 * Math.cos(Math.max(0, d - 3) / 12 * Math.PI)));
    }

    private void hill() {
        for (int x = HX - 14; x <= HX + 14 && x <= EAST; x++) {
            for (int z = HZ - 14; z <= HZ + 15; z++) {
                int h = rise(x, z);
                for (int y = 0; y <= h; y++) {
                    put(x, y, z, y == h ? GRASS : Blocks.DIRT.defaultBlockState());
                }
                if (h > 0 && this.r.nextInt(5) == 0) {
                    put(x, h + 1, z, this.r.nextInt(3) == 0 ? FLOWERS[this.r.nextInt(FLOWERS.length)] : Blocks.GRASS);
                }
            }
        }
        int h = rise(HX, HZ);
        at(HX, h, HZ, Rotation.NONE);
        box(-3, 1, -3, 3, 1, 3, Blocks.AIR);
        tree(-3, -2, 6, Blocks.CHERRY_LOG, Blocks.CHERRY_LEAVES, 4);
        bench(-1, 1, -1, Direction.NORTH, 3);
        for (int i = 0; i < 26; i++) {
            int x = this.r.nextInt(9) - 4, z = this.r.nextInt(9) - 4;
            if (x * x + z * z < 9 && !(x >= -1 && x <= 1 && z <= 1)) {
                put(x, 1, z, Blocks.PINK_PETALS);
            }
        }
        spot("hill", 0, 1, 1, 90);
        at(0, 0, 0, Rotation.NONE);
    }

    private void garden() {
        for (int x = 29; x <= 45; x++) {
            for (int z = -5; z <= 17; z++) {
                boolean e = x == 29 || x == 45 || z == -5 || z == 17;
                if (e && !(x == 29 && z >= 4 && z <= 8)) {
                    put(x, 1, z, Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
                } else if (!e && (z < 1 || z > 11) && this.r.nextInt(5) < 3) {
                    put(x, 1, z, FLOWERS[this.r.nextInt(FLOWERS.length)]);
                }
            }
        }
        box(30, 0, 5, 43, 0, 7, Blocks.SMOOTH_SANDSTONE);
        for (int x = 31; x <= 37; x += 2) {
            for (int z : new int[] { 2, 3, 9, 10 }) {
                put(x, 1, z, stair(Blocks.BIRCH_STAIRS, Direction.WEST, false));
            }
        }
        // an arch of roses
        for (int z : new int[] { 3, 9 }) {
            box(42, 1, z, 42, 4, z, Blocks.STRIPPED_BIRCH_LOG);
        }
        for (int z = 3; z <= 9; z++) {
            put(42, 5, z, Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
            if (z % 2 == 0) {
                put(42, 4, z, hung());
            }
        }
        for (int[] p : new int[][] { { 41, 2 }, { 41, 10 }, { 30, 3 }, { 30, 9 } }) {
            lamp(p[0], p[1], 2);
        }
        tree(33, 14, 5, Blocks.CHERRY_LOG, Blocks.CHERRY_LEAVES, 3);
        tree(41, -2, 5, Blocks.CHERRY_LOG, Blocks.CHERRY_LEAVES, 3);
        spot("garden", 35, 1, 6, -90);
        spot("altar", 40, 1, 6, -90);
        for (int i = 0; i < 9; i++) {
            spot("guest." + i, 30 + i / 2 * 2, 1, i % 2 == 0 ? 4 : 8, -90);
        }
        spot("umbrella", 26, 1, 10, 0);
    }

    private void meadow() {
        for (int x = -45; x <= -26; x++) {
            for (int z = 14; z <= 27; z++) {
                int k = this.r.nextInt(6);
                if (k < 3 && (x + 34) * (x + 34) + (z - 21) * (z - 21) > 9) {
                    put(x, 1, z, k == 0 ? FLOWERS[this.r.nextInt(FLOWERS.length)] : Blocks.GRASS);
                }
            }
        }
        tree(-40, 23, 7, Blocks.OAK_LOG, Blocks.OAK_LEAVES, 4);
        for (int x = -36; x <= -33; x++) {
            for (int z = 20; z <= 22; z++) {
                put(x, 1, z, (x + z & 1) == 0 ? Blocks.RED_CARPET : Blocks.WHITE_CARPET);
            }
        }
        put(-37, 1, 21, Blocks.BARREL);
        spot("meadow", -34, 1.06f, 21, -90);
    }
}
