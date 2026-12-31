package com.slowburn.world;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The city behind the old town: avenues that go north, streets that cross them, and something different on every block. It's drawn a
 * piece at a time, because all of it at once would be a lot to carry. Counted from the same middle as the town.
 */
final class City {
    /** The middles of the avenues (x) and of the streets (z). A road is nine wide, and there are three for walking on each side. */
    static final int[] AV = { -74, -30, 14, 58, 102 }, ST = { -55, -93, -131, -169 };
    static final int RIM = 19, WEST = AV[0] - 8 - RIM, EAST = AV[4] + 8 + RIM, NORTH = ST[3] - 8 - RIM, SOUTH = -47, HIGH = 92, RAIL = 9;

    private final RandomSource r;
    private Draw d;

    City(RandomSource r) {
        this.r = r;
    }

    /** What there is to build, one piece after the other. */
    List<Consumer<Draw>> parts() {
        List<Consumer<Draw>> l = new ArrayList<>();
        for (int i = 0; i < AV.length; i++) {
            int a = i;
            l.add(p -> avenue(AV[a]));
        }
        for (int i = 0; i < ST.length; i++) {
            int a = i;
            l.add(p -> street(ST[a]));
        }
        l.add(p -> harbourStreet());
        l.add(p -> homes(lot(0), row(0)));
        l.add(p -> cinema(lot(1), row(0)));
        l.add(p -> shops(lot(2), row(0)));
        l.add(p -> hotel(lot(3), row(0)));
        l.add(p -> twins(lot(0), row(1)));
        l.add(p -> plaza(lot(1), row(1)));
        l.add(p -> needle(lot(2), row(1)));
        l.add(p -> mall(lot(3), row(1)));
        l.add(p -> fair(lot(0), row(2)));
        l.add(p -> park(lot(1), row(2)));
        l.add(p -> aquarium(lot(2), row(2)));
        l.add(p -> flats(lot(3), row(2)));
        for (int i = 0; i < 3; i++) {
            int a = i;
            l.add(p -> west(row(a), a));
            l.add(p -> east(row(a), a));
        }
        for (int i = 0; i < 4; i++) {
            int a = i;
            l.add(p -> north(lot(a), a));
        }
        l.add(p -> rail());
        l.add(p -> station(WEST));
        l.add(p -> station(EAST - RIM + 1));
        return l;
    }

    void draw(Consumer<Draw> part, Draw on) {
        this.d = on;
        on.at(0, 0, 0, Rotation.NONE);
        part.accept(on);
    }

    /** The first place in from the pavement, on the west and on the south of a block: 29 wide and 23 deep. */
    static int lot(int i) {
        return AV[i] + 8;
    }

    static int row(int j) {
        return ST[j] - 8;
    }

    static final int WIDE = 29, DEEP = 23;

    // ------------------------------------------------------------------ roads

    private static final Block ROAD = Blocks.GRAY_CONCRETE, WALK = Blocks.SMOOTH_STONE, KERB = Blocks.POLISHED_ANDESITE;

    private static boolean crossing(int v, int[] of, int wide) {
        for (int c : of) {
            if (Math.abs(v - c) <= wide) {
                return true;
            }
        }
        return false;
    }

    private void avenue(int c) {
        for (int z = NORTH; z <= SOUTH; z++) {
            boolean cross = crossing(z, ST, 4), stripes = !cross && crossing(z, ST, 7) && !crossing(z, ST, 4);
            for (int x = c - 7; x <= c + 7; x++) {
                int a = Math.abs(x - c);
                Block b = a <= 4 || cross ? ROAD : a == 5 ? KERB : WALK;
                if (a <= 4 && !cross) {
                    if (stripes && crossing(z, ST, 6) && !crossing(z, ST, 4)) {
                        b = Math.floorMod(x - c, 2) == 0 ? Blocks.WHITE_CONCRETE : ROAD;
                    } else if (x == c) {
                        b = Blocks.YELLOW_CONCRETE;
                    }
                } else if (a <= 4 && this.r.nextInt(14) == 0) {
                    b = Blocks.BLACK_CONCRETE;
                }
                if (a > 4 && cross && a != 4) {
                    b = null;
                }
                if (b != null) {
                    this.d.put(x, 0, z, b);
                }
            }
            if (!crossing(z, ST, 8)) {
                furniture(z, c - 5, z, Direction.EAST, c);
                furniture(z, c + 5, z, Direction.WEST, c);
            }
        }
    }

    private void street(int c) {
        for (int x = WEST; x <= EAST; x++) {
            boolean cross = crossing(x, AV, 4);
            for (int z = c - 7; z <= c + 7; z++) {
                int a = Math.abs(z - c);
                Block b = a <= 4 || cross ? ROAD : a == 5 ? KERB : WALK;
                if (a <= 4 && !cross) {
                    if (crossing(x, AV, 6)) {
                        b = Math.floorMod(z - c, 2) == 0 ? Blocks.WHITE_CONCRETE : ROAD;
                    } else if (z == c) {
                        b = Blocks.YELLOW_CONCRETE;
                    }
                }
                if (a > 4 && cross) {
                    // the avenue's own stripes lie there
                    b = crossing(z, new int[] { c }, 6) ? Math.floorMod(x, 2) == 0 ? Blocks.WHITE_CONCRETE : ROAD : ROAD;
                }
                this.d.put(x, 0, z, b);
            }
            if (!crossing(x, AV, 8)) {
                furniture(x, x, c - 5, Direction.SOUTH, c);
                furniture(x, x, c + 5, Direction.NORTH, c);
            }
        }
        for (int a : AV) {
            for (int[] s : new int[][] { { -5, -5 }, { 5, 5 }, { -5, 5 }, { 5, -5 } }) {
                light(a + s[0], c + s[1]);
            }
        }
    }

    /** Traffic lights. */
    private void light(int x, int z) {
        this.d.box(x, 1, z, x, 3, z, Blocks.POLISHED_BLACKSTONE_WALL);
        this.d.put(x, 4, z, Blocks.GREEN_GLAZED_TERRACOTTA);
        this.d.put(x, 4, z, Blocks.VERDANT_FROGLIGHT);
        this.d.put(x, 5, z, Blocks.BLACK_CONCRETE);
        this.d.put(x, 6, z, Blocks.REDSTONE_BLOCK);
    }

    /** Lamps, trees, benches, bins and bicycles, along the edge of the pavement. */
    private void furniture(int k, int x, int z, Direction in, int seed) {
        int m = Math.floorMod(k + seed, 12);
        if (m == 0) {
            this.d.box(x, 1, z, x, 5, z, Blocks.ANDESITE_WALL);
            this.d.put(x, 6, z, Blocks.POLISHED_ANDESITE);
            this.d.put(x + in.getStepX(), 6, z + in.getStepZ(), SLAB_TOP);
            this.d.put(x + in.getStepX(), 5, z + in.getStepZ(), Blocks.SEA_LANTERN);
        } else if (m == 6) {
            this.d.put(x, 0, z, Blocks.GRASS_BLOCK);
            boolean pink = Math.floorMod(seed, 3) == 1;
            this.d.tree(x, z, 5, pink ? Blocks.CHERRY_LOG : Blocks.BIRCH_LOG, pink ? Blocks.CHERRY_LEAVES : Blocks.OAK_LEAVES, 2);
        } else if (m == 3 && this.r.nextInt(3) == 0) {
            this.d.put(x, 1, z, Blocks.CAULDRON);
        } else if (m == 9) {
            this.d.put(x, 1, z, Draw.stair(Blocks.DARK_OAK_STAIRS, in, false));
        }
    }

    private static final BlockState SLAB_TOP = Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);

    /** From the old square to the first avenue. */
    private void harbourStreet() {
        for (int z = -48; z <= -16; z++) {
            for (int x = 10; x <= 18; x++) {
                int a = Math.abs(x - 14);
                this.d.put(x, 0, z, a <= 1 ? x == 14 && Math.floorMod(z, 4) < 2 ? Blocks.WHITE_CONCRETE : ROAD : a == 2 ? KERB : WALK);
                for (int y = 1; y <= 6; y++) {
                    this.d.put(x, y, z, Blocks.AIR);
                }
            }
            if (Math.floorMod(z, 9) == 0) {
                for (int x : new int[] { 9, 19 }) {
                    this.d.put(x, 0, z, WALK);
                    this.d.box(x, 1, z, x, 3, z, Blocks.DARK_OAK_FENCE);
                    this.d.put(x, 4, z, Blocks.LANTERN);
                }
            }
        }
        // where the old town stops and the new one begins
        for (int x : new int[] { 9, 19 }) {
            this.d.box(x, 1, -46, x, 9, -45, Blocks.BRICKS);
            this.d.put(x, 10, -46, Blocks.LANTERN);
        }
        this.d.box(9, 9, -46, 19, 11, -45, Blocks.BLACK_CONCRETE);
        text("BAY", 10 - 1 + 0, 8 + 0, -44, Direction.SOUTH, Blocks.OCHRE_FROGLIGHT, 0);
    }

    /** The line that runs over the second street, on legs. */
    private void rail() {
        int z = ST[1];
        for (int x = WEST; x <= EAST; x++) {
            this.d.box(x, RAIL - 1, z - 1, x, RAIL - 1, z + 1, Blocks.LIGHT_GRAY_CONCRETE);
            this.d.put(x, RAIL, z, Blocks.IRON_BLOCK);
            if (Math.floorMod(x, 11) == 5 && !crossing(x, AV, 6)) {
                this.d.box(x, 1, z, x, RAIL - 2, z, Blocks.LIGHT_GRAY_CONCRETE);
                this.d.put(x, 1, z, Blocks.YELLOW_CONCRETE);
                this.d.put(x, RAIL - 2, z - 1, Blocks.SEA_LANTERN);
                this.d.put(x, RAIL - 2, z + 1, Blocks.SEA_LANTERN);
            }
        }
    }

    // ------------------------------------------------------------------ letters made of light

    private static final String[] FONT = { "A010101111101101", "B110101110101110", "C011100100100011", "D110101101101110", "E111100110100111", "F111100110100100", "G011100101101011", "H101101111101101", "I111010010010111", "J001001001101010", "K101101110101101",
            "L100100100100111", "M101111111101101", "N110101101101101", "O010101101101010", "P110101110100100", "Q010101101111011", "R110101110101101", "S011100010001110", "T111010010010010", "U101101101101111", "V101101101101010", "W101101111111101", "X101101010101101",
            "Y101101010010010", "Z111001010100111", "*000101010101000", "<010111111010000" };

    /** Words on a wall, three across and five high for every letter. y is the bottom of the letters. They're read from the side they face. */
    private void text(String s, int x, int y, int z, Direction f, Block b, int gap) {
        int o = 0;
        for (char c : s.toCharArray()) {
            for (String k : FONT) {
                if (k.charAt(0) == c) {
                    for (int i = 0; i < 15; i++) {
                        if (k.charAt(i + 1) == '1') {
                            int u = o + i % 3, v = 4 - i / 3;
                            switch (f) {
                                case SOUTH -> this.d.put(x + u, y + v, z, b);
                                case NORTH -> this.d.put(x - u, y + v, z, b);
                                case EAST -> this.d.put(x, y + v, z - u, b);
                                default -> this.d.put(x, y + v, z + u, b);
                            }
                        }
                    }
                }
            }
            o += 4 + gap;
        }
    }

    /** The same, one letter under the other. */
    private void down(String s, int x, int top, int z, Direction f, Block b) {
        for (int i = 0; i < s.length(); i++) {
            text(s.substring(i, i + 1), x, top - 4 - i * 6, z, f, b, 0);
        }
    }

    // ------------------------------------------------------------------ towers

    /** What a tower's skin is: between the windows, the windows, and every how many blocks there's something between them. */
    private record Skin(Block rib, Block glass, Block band, int every, int floor) {
    }

    private static final Skin GLASS = new Skin(Blocks.WHITE_CONCRETE, Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.LIGHT_BLUE_STAINED_GLASS, 7, 4), DARK = new Skin(Blocks.BLACK_CONCRETE, Blocks.GRAY_STAINED_GLASS, Blocks.BLACK_CONCRETE, 5, 4),
            STONE = new Skin(Blocks.SMOOTH_SANDSTONE, Blocks.GLASS, Blocks.CUT_SANDSTONE, 3, 4), BRICK = new Skin(Blocks.BRICKS, Blocks.GLASS, Blocks.BRICKS, 3, 4), TEAL = new Skin(Blocks.QUARTZ_BLOCK, Blocks.CYAN_STAINED_GLASS, Blocks.QUARTZ_BLOCK, 4, 5),
            ROSE = new Skin(Blocks.PINK_TERRACOTTA, Blocks.GLASS, Blocks.WHITE_TERRACOTTA, 3, 4), STEEL = new Skin(Blocks.LIGHT_GRAY_CONCRETE, Blocks.BLUE_STAINED_GLASS, Blocks.LIGHT_GRAY_CONCRETE, 6, 4);

    /** x0, z0 is its north-west corner. It stands from y0 to y0 + h. */
    private void tower(int x0, int z0, int w, int dp, int y0, int h, Skin k) {
        int x1 = x0 + w - 1, z1 = z0 + dp - 1;
        for (int y = y0; y <= y0 + h; y++) {
            int f = (y - y0) % k.floor;
            boolean plate = f == 0 || y == y0 + h, lit = this.r.nextInt(10) < 7;
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    boolean ex = x == x0 || x == x1, ez = z == z0 || z == z1;
                    if (!ex && !ez) {
                        Block window = f == k.floor - 1 && y < y0 + h ? window(x, z, x0, z0, x1, z1, y / k.floor, k.every) : null;
                        if (window != null) {
                            this.d.put(x, y, z, window);
                        } else if (plate) {
                            this.d.put(x, y, z, y == y0 + h ? Blocks.SMOOTH_STONE : Blocks.LIGHT_GRAY_CONCRETE);
                        } else if (f == k.floor - 1 && lit && (x - x0) % 5 == 2 && (z - z0) % 5 == 2) {
                            this.d.put(x, y, z, this.r.nextInt(4) == 0 ? Blocks.OCHRE_FROGLIGHT : Blocks.SEA_LANTERN);
                        } else {
                            this.d.put(x, y, z, Blocks.AIR);
                        }
                        continue;
                    }
                    int along = ez ? x - x0 : z - z0;
                    this.d.put(x, y, z, ex && ez || along % k.every == 0 ? k.rib : plate ? k.band : k.glass);
                }
            }
        }
    }

    /** Somebody's in, and their lamp's on: what hangs just inside this window, or null. */
    private static Block window(int x, int z, int x0, int z0, int x1, int z1, int floor, int every) {
        int side = z == z1 - 1 ? 0 : z == z0 + 1 ? 1 : x == x1 - 1 ? 2 : x == x0 + 1 ? 3 : -1;
        if (side < 0) {
            return null;
        }
        int along = side < 2 ? x - x0 : z - z0, in = along % every;
        if (in == 0 || every > 4 && (in == 1 || in == every - 1)) {
            return null;
        }
        int h = (x0 * 31 + z0 * 17 + side * 7919 + floor * 104729 + along / every * 1299709) * 0x5DEECE6D;
        h ^= h >>> 15;
        return switch (Math.floorMod(h, 20)) {
            case 0, 1, 2, 3, 4 -> Blocks.OCHRE_FROGLIGHT;
            case 5, 6, 7 -> Blocks.SHROOMLIGHT;
            case 8, 9 -> Blocks.SEA_LANTERN;
            case 10 -> Blocks.PEARLESCENT_FROGLIGHT;
            default -> null;
        };
    }

    /** Light that comes from nowhere, for rooms that ought to be dim and not black. */
    private void glow(int x, int y, int z, int much) {
        this.d.put(x, y, z, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, much));
    }

    /** What's on a roof. */
    private void roof(int x0, int z0, int w, int dp, int y, int kind) {
        for (int x = x0; x < x0 + w; x++) {
            for (int z = z0; z < z0 + dp; z++) {
                if (x == x0 || z == z0 || x == x0 + w - 1 || z == z0 + dp - 1) {
                    this.d.put(x, y + 1, z, Blocks.POLISHED_ANDESITE_SLAB);
                }
            }
        }
        int cx = x0 + w / 2, cz = z0 + dp / 2;
        switch (kind) {
            case 0 -> {
                // somewhere for a helicopter
                for (int x = -4; x <= 4; x++) {
                    for (int z = -4; z <= 4; z++) {
                        double q = Math.sqrt(x * x + z * z);
                        if (q < 4.7) {
                            boolean hh = Math.abs(x) == 2 && Math.abs(z) <= 2 || z == 0 && Math.abs(x) <= 2;
                            this.d.put(cx + x, y, cz + z, q > 3.7 ? Blocks.YELLOW_CONCRETE : hh ? Blocks.WHITE_CONCRETE : Blocks.GRAY_CONCRETE);
                        }
                    }
                }
            }
            case 1 -> {
                this.d.box(cx - 2, y + 1, cz - 2, cx + 2, y + 3, cz + 2, Blocks.LIGHT_GRAY_CONCRETE);
                this.d.box(cx, y + 4, cz, cx, y + 9, cz, Blocks.IRON_BARS);
                this.d.put(cx, y + 10, cz, Blocks.REDSTONE_BLOCK);
                for (int i = 0; i < 4; i++) {
                    this.d.put(x0 + 2 + this.r.nextInt(Math.max(1, w - 4)), y + 1, z0 + 2 + this.r.nextInt(Math.max(1, dp - 4)), Blocks.IRON_TRAPDOOR);
                }
            }
            default -> {
                // a garden nobody sees from below
                this.d.box(x0 + 1, y, z0 + 1, x0 + w - 2, y, z0 + dp - 2, Blocks.GRASS_BLOCK);
                for (int i = 0; i < w * dp / 9; i++) {
                    this.d.put(x0 + 1 + this.r.nextInt(w - 2), y + 1, z0 + 1 + this.r.nextInt(dp - 2), this.r.nextInt(3) == 0 ? leaves(Blocks.FLOWERING_AZALEA_LEAVES) : this.r.nextBoolean() ? Blocks.AZURE_BLUET.defaultBlockState() : Blocks.GRASS.defaultBlockState());
                }
                this.d.box(cx - 1, y + 1, cz - 1, cx + 1, y + 1, cz + 1, Blocks.AIR);
            }
        }
    }

    private static BlockState leaves(Block b) {
        return b.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    }

    /** A way in: glass doors that always stand open, and a roof over them. */
    private void entrance(int x, int z, int wide, Direction f, Block over) {
        for (int i = -wide; i <= wide; i++) {
            int px = x + (f.getAxis() == Direction.Axis.Z ? i : 0), pz = z + (f.getAxis() == Direction.Axis.Z ? 0 : i);
            for (int y = 1; y <= 3; y++) {
                this.d.put(px, y, pz, Blocks.AIR);
            }
            for (int o = 1; o <= 2; o++) {
                this.d.put(px + f.getStepX() * o, 4, pz + f.getStepZ() * o, over);
            }
        }
    }

    private void ground(int x, int z, Block b) {
        this.d.box(x, 0, z - DEEP + 1, x + WIDE - 1, 0, z, b);
    }

    // ------------------------------------------------------------------ what stands on each block. x is its west side, z its south side

    private void homes(int x, int z) {
        ground(x, z, Blocks.GRASS_BLOCK);
        tower(x, z - 10, 13, 11, 0, 24, BRICK);
        roof(x, z - 10, 13, 11, 24, 2);
        tower(x + 16, z - 10, 13, 11, 0, 20, ROSE);
        roof(x + 16, z - 10, 13, 11, 20, 1);
        entrance(x + 6, z, 1, Direction.SOUTH, Blocks.DARK_OAK_SLAB);
        entrance(x + 22, z, 1, Direction.SOUTH, Blocks.DARK_OAK_SLAB);
        // balconies, some of them with somebody's plants
        for (int y = 5; y <= 21; y += 4) {
            for (int a : new int[] { x + 1, x + 7, x + 17, x + 23 }) {
                if (a > x + 13 && y > 17) {
                    continue;
                }
                this.d.box(a + 1, y - 1, z + 1, a + 4, y - 1, z + 1, Blocks.SMOOTH_STONE_SLAB);
                this.d.box(a + 1, y, z + 1, a + 4, y, z + 1, Blocks.IRON_BARS);
                if (this.r.nextBoolean()) {
                    this.d.put(a + 1 + this.r.nextInt(4), y + 1, z + 1, leaves(Blocks.AZALEA_LEAVES));
                }
            }
        }
        // a yard at the back with trees, a swing and washing
        this.d.tree(x + 5, z - 17, 5, Blocks.OAK_LOG, Blocks.OAK_LEAVES, 3);
        this.d.tree(x + 23, z - 17, 6, Blocks.CHERRY_LOG, Blocks.CHERRY_LEAVES, 3);
        for (int i = x + 10; i <= x + 18; i++) {
            this.d.put(i, 4, z - 16, Blocks.CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.X));
            if (i % 2 == 0) {
                this.d.box(i, 2, z - 16, i, 3, z - 16, new Block[] { Blocks.WHITE_WOOL, Blocks.LIGHT_BLUE_WOOL, Blocks.PINK_WOOL }[this.r.nextInt(3)]);
            }
        }
        this.d.box(x + 9, 1, z - 16, x + 9, 4, z - 16, Blocks.SPRUCE_FENCE);
        this.d.box(x + 19, 1, z - 16, x + 19, 4, z - 16, Blocks.SPRUCE_FENCE);
    }

    private void cinema(int x, int z) {
        ground(x, z, Blocks.BLACK_CONCRETE);
        int x1 = x + WIDE - 1, z0 = z - DEEP + 1;
        this.d.box(x, 1, z0, x1, 15, z, Blocks.AIR);
        for (int y = 1; y <= 15; y++) {
            for (int a = x; a <= x1; a++) {
                this.d.put(a, y, z0, Blocks.RED_TERRACOTTA);
                this.d.put(a, y, z, y < 6 ? a % 4 == 0 ? Blocks.POLISHED_BLACKSTONE : Blocks.GLASS : Blocks.BLACK_CONCRETE);
            }
            for (int b = z0; b <= z; b++) {
                this.d.put(x, y, b, y % 5 == 0 ? Blocks.BLACK_CONCRETE : Blocks.RED_TERRACOTTA);
                this.d.put(x1, y, b, y % 5 == 0 ? Blocks.BLACK_CONCRETE : Blocks.RED_TERRACOTTA);
            }
        }
        this.d.box(x, 16, z0, x1, 16, z, Blocks.BLACK_CONCRETE);
        // the front of it: a roof of light bulbs, and the name
        this.d.box(x + 4, 6, z + 1, x1 - 4, 6, z + 4, Blocks.POLISHED_BLACKSTONE);
        for (int a = x + 4; a <= x1 - 4; a++) {
            this.d.put(a, 6, z + 4, a % 2 == 0 ? Blocks.OCHRE_FROGLIGHT : Blocks.RED_CONCRETE);
            if (a % 3 == 0) {
                this.d.put(a, 5, z + 2, Blocks.GLOWSTONE);
            }
        }
        text("CINEMA", x + 3, 9, z + 1, Direction.SOUTH, Blocks.PEARLESCENT_FROGLIGHT, 0);
        String[] heart = { "01100110", "11111111", "11111111", "01111110", "00111100", "00011000" };
        for (int i = 0; i < 48; i++) {
            if (heart[i / 8].charAt(i % 8) == '1') {
                this.d.put(x + 11 + i % 8, 22 - i / 8, z, Blocks.PEARLESCENT_FROGLIGHT);
                this.d.put(x + 11 + i % 8, 22 - i / 8, z - 1, Blocks.RED_CONCRETE);
            }
        }
        entrance(x + 14, z, 2, Direction.SOUTH, Blocks.POLISHED_BLACKSTONE_SLAB);
        this.d.box(x + 12, 6, z + 1, x + 16, 6, z + 4, Blocks.POLISHED_BLACKSTONE);
        // the foyer
        this.d.box(x + 1, 0, z - 4, x1 - 1, 0, z - 1, Blocks.RED_CONCRETE);
        this.d.box(x + 20, 1, z - 3, x + 25, 1, z - 3, Blocks.DARK_OAK_PLANKS);
        this.d.put(x + 21, 2, z - 3, Blocks.HAY_BLOCK);
        this.d.put(x + 24, 2, z - 3, Blocks.CAKE);
        this.d.box(x + 1, 1, z - 5, x1 - 1, 15, z - 5, Blocks.RED_TERRACOTTA);
        this.d.box(x + 13, 1, z - 5, x + 15, 3, z - 5, Blocks.AIR);
        for (int a = x + 3; a < x1; a += 6) {
            this.d.put(a, 5, z - 2, Blocks.SEA_LANTERN);
        }
        // the dark, and the screen at the far end of it
        for (int row = 0; row < 7; row++) {
            int b = z - 7 - row;
            for (int a = x + 2; a <= x1 - 2; a++) {
                boolean aisle = Math.abs(a - (x + 14)) <= 1;
                int h = Math.max(0, 5 - row);
                if (h > 0) {
                    this.d.box(a, 1, b, a, h, b, Blocks.BLACK_CONCRETE);
                }
                if (row == 2 && a >= x + 7 && a <= x + 11) {
                    // the seat for two
                    this.d.put(a, h + 1, b, Blocks.CRIMSON_SLAB);
                } else if (!aisle) {
                    this.d.put(a, h + 1, b, Draw.stair(Blocks.CRIMSON_STAIRS, Direction.SOUTH, false));
                } else if (row < 6) {
                    this.d.put(a, h + 1, b, Blocks.RED_CARPET);
                }
            }
        }
        this.d.box(x + 13, 1, z - 6, x + 15, 5, z - 6, Blocks.AIR);
        for (int i = 0; i < 5; i++) {
            this.d.put(x + 14, 1 + i, z - 6, Draw.stair(Blocks.BLACKSTONE_STAIRS, Direction.NORTH, false));
        }
        for (int a = x + 4; a <= x1 - 4; a++) {
            for (int y = 3; y <= 12; y++) {
                boolean e = a == x + 4 || a == x1 - 4 || y == 3 || y == 12;
                // a sunset over the sea, with two people looking at it
                int u = a - x - 14, v = y - 5;
                Block k = u * u + v * v < 28 && y >= 5 ? Blocks.SHROOMLIGHT : y < 5 ? (a + y) % 5 == 0 ? Blocks.SHROOMLIGHT : Blocks.BLUE_CONCRETE : y < 8 ? Blocks.ORANGE_CONCRETE : y < 10 ? Blocks.PINK_CONCRETE : Blocks.MAGENTA_CONCRETE;
                if ((u == -1 || u == 1) && y <= 7) {
                    k = Blocks.BLACK_CONCRETE;
                }
                this.d.put(a, y, z0 + 1, e ? Blocks.BLACK_CONCRETE : k);
            }
        }
        // they never turn all of the lights down
        for (int a = x + 5; a <= x1 - 5; a += 6) {
            glow(a, 7, z - 9, 11);
            glow(a, 5, z - 14, 10);
        }
        this.d.spot("cinema", x + 9, 4.5f, z - 9, -90);
    }

    private void shops(int x, int z) {
        ground(x, z, Blocks.POLISHED_DIORITE);
        // a street of shops under one glass roof, with a café on the corner
        int x1 = x + WIDE - 1, z0 = z - DEEP + 1;
        Block[] front = { Blocks.PINK_CONCRETE, Blocks.LIGHT_BLUE_CONCRETE, Blocks.LIME_CONCRETE, Blocks.YELLOW_CONCRETE };
        Block[] awning = { Blocks.PINK_WOOL, Blocks.LIGHT_BLUE_WOOL, Blocks.LIME_WOOL, Blocks.YELLOW_WOOL };
        for (int s = 0; s < 4; s++) {
            int a = x + s * 7, w = 7;
            this.d.box(a, 1, z0, a + w - 1, 7, z0 + 8, Blocks.AIR);
            for (int y = 1; y <= 7; y++) {
                for (int q = a; q < a + w; q++) {
                    this.d.put(q, y, z0, Blocks.WHITE_CONCRETE);
                    this.d.put(q, y, z0 + 8, y > 4 ? front[s] : q == a || q == a + w - 1 ? Blocks.WHITE_CONCRETE : Blocks.GLASS);
                }
                this.d.box(a, y, z0, a, y, z0 + 8, Blocks.WHITE_CONCRETE);
                this.d.box(a + w - 1, y, z0, a + w - 1, y, z0 + 8, Blocks.WHITE_CONCRETE);
            }
            this.d.box(a, 8, z0, a + w - 1, 8, z0 + 8, Blocks.SMOOTH_STONE);
            this.d.box(a + 3, 1, z0 + 8, a + 3, 2, z0 + 8, Blocks.AIR);
            for (int q = a; q < a + w; q++) {
                this.d.put(q, 4, z0 + 9, q % 2 == 0 ? awning[s] : Blocks.WHITE_WOOL);
            }
            this.d.put(a + 3, 7, z0 + 4, Blocks.SEA_LANTERN);
        }
        // what they sell: flowers, books, cakes, and an arcade with its lights on
        for (int i = 1; i < 6; i++) {
            this.d.put(x + i, 1, z0 + 6, new Block[] { Blocks.POTTED_RED_TULIP, Blocks.POTTED_ALLIUM, Blocks.POTTED_OXEYE_DAISY, Blocks.POTTED_CORNFLOWER, Blocks.POTTED_POPPY }[i - 1]);
            this.d.box(x + 7 + i, 1, z0 + 1, x + 7 + i, 4, z0 + 1, Blocks.BOOKSHELF);
        }
        this.d.box(x + 15, 1, z0 + 5, x + 19, 1, z0 + 5, Blocks.PINK_CONCRETE);
        this.d.put(x + 16, 2, z0 + 5, Blocks.CAKE);
        this.d.put(x + 18, 2, z0 + 5, Blocks.CAKE);
        for (int i = 0; i < 5; i += 2) {
            for (int b : new int[] { z0 + 1, z0 + 5 }) {
                this.d.put(x + 22 + i, 1, b, Blocks.BLACK_CONCRETE);
                this.d.put(x + 22 + i, 2, b, new Block[] { Blocks.PEARLESCENT_FROGLIGHT, Blocks.VERDANT_FROGLIGHT, Blocks.OCHRE_FROGLIGHT }[i / 2]);
                this.d.put(x + 22 + i, 3, b, Blocks.PURPLE_CONCRETE);
            }
        }
        this.d.spot("arcade", x + 24, 1, z0 + 3, 180);
        text("WIN", x1 - 10, 9, z0 + 8, Direction.SOUTH, Blocks.VERDANT_FROGLIGHT, 0);
        text("SHOP", x, 9, z0 + 8, Direction.SOUTH, Blocks.PEARLESCENT_FROGLIGHT, 0);
        // the café: all windows
        int cz = z - 9;
        for (int y = 1; y <= 5; y++) {
            for (int a = x; a <= x + 12; a++) {
                for (int b = cz; b <= z; b++) {
                    boolean e = a == x || a == x + 12 || b == cz || b == z;
                    this.d.put(a, y, b, !e ? Blocks.AIR : (a == x || a == x + 12) && (b == cz || b == z) ? Blocks.STRIPPED_OAK_LOG : Blocks.GLASS);
                }
            }
        }
        this.d.box(x - 0, 6, cz, x + 12, 6, z, Blocks.OAK_PLANKS);
        this.d.box(x + 1, 0, cz + 1, x + 11, 0, z - 1, Blocks.OAK_PLANKS);
        this.d.box(x + 1, 6, cz + 1, x + 11, 6, z - 1, Blocks.GLASS);
        entrance(x + 6, z, 1, Direction.SOUTH, Blocks.OAK_SLAB);
        this.d.box(x + 1, 1, cz + 2, x + 6, 1, cz + 2, Blocks.SPRUCE_PLANKS);
        this.d.put(x + 2, 2, cz + 2, Blocks.BREWING_STAND);
        this.d.put(x + 4, 2, cz + 2, Blocks.CAKE);
        for (int[] t : new int[][] { { 3, 5 }, { 9, 5 }, { 9, 2 }, { 3, 7 } }) {
            this.d.table(x + t[0], 1, cz + t[1]);
            this.d.put(x + t[0] - 1, 1, cz + t[1], Draw.stair(Blocks.OAK_STAIRS, Direction.WEST, false));
            this.d.put(x + t[0] + 1, 1, cz + t[1], Draw.stair(Blocks.OAK_STAIRS, Direction.EAST, false));
        }
        for (int a = x + 3; a <= x + 9; a += 3) {
            this.d.put(a, 5, cz + 5, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        text("CAFE", x + 0, 7, z, Direction.SOUTH, Blocks.OCHRE_FROGLIGHT, 0);
        this.d.spot("cafe", x + 6, 1, cz + 5, 180);
        // tables in the open, under parasols
        for (int[] t : new int[][] { { 17, 3 }, { 22, 6 }, { 26, 2 }, { 17, 8 } }) {
            int a = x + t[0], b = z - t[1];
            this.d.table(a, 1, b);
            this.d.box(a, 2, b, a, 3, b, Blocks.OAK_FENCE);
            Block c = awning[this.r.nextInt(4)];
            this.d.box(a - 1, 4, b - 1, a + 1, 4, b + 1, c);
            this.d.put(a - 1, 1, b, Draw.stair(Blocks.OAK_STAIRS, Direction.WEST, false));
            this.d.put(a + 1, 1, b, Draw.stair(Blocks.OAK_STAIRS, Direction.EAST, false));
        }
    }

    private void hotel(int x, int z) {
        ground(x, z, Blocks.POLISHED_GRANITE);
        tower(x + 2, z - 20, 25, 19, 0, 12, STONE);
        tower(x + 5, z - 17, 19, 13, 12, 36, STONE);
        tower(x + 8, z - 15, 13, 9, 48, 10, TEAL);
        roof(x + 8, z - 15, 13, 9, 58, 1);
        roof(x + 5, z - 17, 19, 13, 48, 3);
        tower(x + 8, z - 15, 13, 9, 48, 10, TEAL);
        // gold along its edges, all the way up
        for (int[] c : new int[][] { { x + 5, z - 17 }, { x + 23, z - 17 }, { x + 5, z - 5 }, { x + 23, z - 5 } }) {
            for (int y = 13; y <= 48; y += 1) {
                this.d.put(c[0], y, c[1], y % 6 == 0 ? Blocks.OCHRE_FROGLIGHT : Blocks.GOLD_BLOCK);
            }
        }
        entrance(x + 14, z - 2, 2, Direction.SOUTH, Blocks.GOLD_BLOCK);
        this.d.box(x + 12, 0, z - 1, x + 16, 0, z, Blocks.RED_CONCRETE);
        this.d.box(x + 5, 1, z - 18, x + 23, 3, z - 4, Blocks.AIR);
        this.d.box(x + 13, 1, z - 14, x + 15, 1, z - 14, Blocks.DARK_OAK_PLANKS);
        this.d.box(x + 12, 0, z - 13, x + 16, 0, z - 3, Blocks.RED_CONCRETE);
        down("HOTEL", x + 13, 45, z - 4, Direction.SOUTH, Blocks.REDSTONE_BLOCK);
        down("HOTEL", x + 13, 45, z - 4, Direction.SOUTH, Blocks.OCHRE_FROGLIGHT);
        for (int a : new int[] { x + 9, x + 19 }) {
            this.d.put(a, 1, z, leaves(Blocks.FLOWERING_AZALEA_LEAVES));
            this.d.put(a, 2, z, leaves(Blocks.FLOWERING_AZALEA_LEAVES));
        }
    }

    private void twins(int x, int z) {
        ground(x, z, Blocks.POLISHED_ANDESITE);
        tower(x + 1, z - 19, 12, 17, 0, 56, GLASS);
        roof(x + 1, z - 19, 12, 17, 56, 1);
        tower(x + 16, z - 19, 12, 17, 0, 44, DARK);
        roof(x + 16, z - 19, 12, 17, 44, 0);
        // a bridge between them
        this.d.box(x + 13, 28, z - 13, x + 15, 28, z - 9, Blocks.LIGHT_GRAY_CONCRETE);
        this.d.box(x + 13, 32, z - 13, x + 15, 32, z - 9, Blocks.LIGHT_GRAY_CONCRETE);
        this.d.box(x + 13, 29, z - 13, x + 15, 31, z - 13, Blocks.LIGHT_BLUE_STAINED_GLASS);
        this.d.box(x + 13, 29, z - 9, x + 15, 31, z - 9, Blocks.LIGHT_BLUE_STAINED_GLASS);
        this.d.box(x + 14, 31, z - 11, x + 14, 31, z - 11, Blocks.SEA_LANTERN);
        entrance(x + 6, z - 3, 1, Direction.SOUTH, Blocks.SMOOTH_STONE_SLAB);
        entrance(x + 21, z - 3, 1, Direction.SOUTH, Blocks.SMOOTH_STONE_SLAB);
        for (int a = x + 2; a < x + 28; a += 5) {
            if (a % 3 != 0) {
                this.d.put(a, 0, z - 1, Blocks.GRASS_BLOCK);
                this.d.tree(a, z - 1, 6, Blocks.BIRCH_LOG, Blocks.BIRCH_LEAVES, 2);
            }
        }
        down("LUX", x + 17, 40, z - 2, Direction.SOUTH, Blocks.SEA_LANTERN);
    }

    private void plaza(int x, int z) {
        int cx = x + 14, cz = z - 11;
        for (int a = x; a < x + WIDE; a++) {
            for (int b = z - DEEP + 1; b <= z; b++) {
                double q = Math.sqrt((a - cx) * (a - cx) + (b - cz) * (b - cz) * 1.4);
                this.d.put(a, 0, b, (int) q % 4 == 3 ? Blocks.POLISHED_DEEPSLATE : (a + b & 1) == 0 ? Blocks.POLISHED_ANDESITE : Blocks.SMOOTH_STONE);
            }
        }
        // water that comes out of the ground, lit from under it
        for (int[] p : new int[][] { { 0, 0 }, { 3, 0 }, { -3, 0 }, { 0, 3 }, { 0, -3 }, { 2, 2 }, { -2, 2 }, { 2, -2 }, { -2, -2 } }) {
            this.d.put(cx + p[0], 0, cz + p[1], Blocks.SEA_LANTERN);
            int h = p[0] == 0 && p[1] == 0 ? 4 : 2;
            for (int y = 1; y <= h; y++) {
                this.d.put(cx + p[0], y, cz + p[1], y == h ? Blocks.LIGHT_BLUE_STAINED_GLASS : Blocks.WHITE_STAINED_GLASS);
            }
        }
        // screens as big as houses
        screen(x + 1, 6, z - DEEP + 1, 13, 12, Direction.SOUTH, 0);
        screen(x + 15, 9, z - DEEP + 1, 13, 14, Direction.SOUTH, 1);
        for (int a : new int[] { x + 3, x + 11, x + 17, x + 25 }) {
            this.d.box(a, 1, z - DEEP + 1, a, 8, z - DEEP + 1, Blocks.POLISHED_BLACKSTONE);
        }
        for (int[] p : new int[][] { { 3, 3 }, { 25, 3 }, { 3, 15 }, { 25, 15 } }) {
            int a = x + p[0], b = z - p[1];
            this.d.box(a - 1, 1, b - 1, a + 1, 1, b + 1, Blocks.SMOOTH_STONE_SLAB);
            this.d.put(a, 0, b, Blocks.GRASS_BLOCK);
            this.d.tree(a, b, 5, Blocks.CHERRY_LOG, Blocks.CHERRY_LEAVES, 3);
        }
        // somewhere to eat something on a stick
        for (int s = 0; s < 3; s++) {
            int a = x + 7 + s * 6, b = z - 1;
            Block c = new Block[] { Blocks.RED_WOOL, Blocks.ORANGE_WOOL, Blocks.CYAN_WOOL }[s];
            this.d.box(a, 1, b, a + 2, 1, b, Blocks.SPRUCE_PLANKS);
            this.d.put(a, 2, b, Blocks.SPRUCE_FENCE);
            this.d.put(a + 2, 2, b, Blocks.SPRUCE_FENCE);
            this.d.put(a, 3, b, Blocks.SPRUCE_FENCE);
            this.d.put(a + 2, 3, b, Blocks.SPRUCE_FENCE);
            this.d.box(a, 4, b - 1, a + 2, 4, b + 1, c);
            this.d.put(a + 1, 2, b, s == 0 ? Blocks.CAMPFIRE : s == 1 ? Blocks.PUMPKIN : Blocks.MELON);
            this.d.put(a + 1, 3, b, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        this.d.spot("plaza", cx, 1, cz + 6, 180);
        float[][] s = { { -7, 4 }, { 7, 4 }, { -8, -3 }, { 8, -3 }, { 4, 7 }, { -5, 7 }, { 9, 2 }, { -9, 1 }, { 5, -6 }, { -4, -6 } };
        for (int i = 0; i < 10; i++) {
            this.d.spot("city." + i, cx + s[i][0], 1, cz + s[i][1], (float) Math.toDegrees(Math.atan2(s[i][0], -s[i][1])));
        }
    }

    /** A picture in lights: 0 is a heart, 1 a cup of coffee, 2 waves and a moon. */
    private void screen(int x, int y, int z, int w, int h, Direction f, int what) {
        for (int i = 0; i < w; i++) {
            for (int j = 0; j < h; j++) {
                boolean e = i == 0 || j == 0 || i == w - 1 || j == h - 1;
                float u = (i - (w - 1) / 2f), v = (j - (h - 1) / 2f);
                Block b;
                if (e) {
                    b = Blocks.BLACK_CONCRETE;
                } else if (what == 0) {
                    float a = u / 3.6f, c = v / 3.6f + 0.15f, q = a * a + c * c - 0.8f;
                    b = q * q * q - a * a * c * c * c < 0 ? Blocks.PEARLESCENT_FROGLIGHT : j % 4 == 1 ? Blocks.PURPLE_CONCRETE : Blocks.MAGENTA_CONCRETE;
                } else if (what == 1) {
                    boolean cup = Math.abs(u) <= 3 - Math.max(0, -v - 1) * 0.4f && v < 1 && v > -4, ear = u > 3 && u <= 5 && v < 0 && v > -3 && !(u == 4 && v > -2 && v < -1), steam = v >= 2 && v < 6 && Math.abs(u - Math.sin(v * 1.4) * 1.3) < 0.7;
                    b = cup ? v > 0 ? Blocks.BROWN_CONCRETE : Blocks.SEA_LANTERN : ear ? Blocks.SEA_LANTERN : steam ? Blocks.WHITE_CONCRETE : Blocks.SHROOMLIGHT;
                } else {
                    b = (u - 2) * (u - 2) + (v - 2) * (v - 2) < 5 ? Blocks.OCHRE_FROGLIGHT : v < -1 + Math.sin(i * 1.1) ? (i + j) % 3 == 0 ? Blocks.SEA_LANTERN : Blocks.BLUE_CONCRETE : Blocks.BLACK_CONCRETE;
                }
                if (f.getAxis() == Direction.Axis.Z) {
                    this.d.put(x + i, y + j, z, b);
                } else {
                    this.d.put(x, y + j, z + i, b);
                }
            }
        }
    }

    static final int TOP = 66;

    private void needle(int x, int z) {
        ground(x, z, Blocks.POLISHED_DEEPSLATE);
        int cx = x + 14, cz = z - 11;
        for (int[] g : new int[][] { { 1, 1 }, { 23, 1 }, { 1, 17 }, { 23, 17 } }) {
            this.d.box(x + g[0], 0, z - g[1] - 4, x + g[0] + 4, 0, z - g[1], Blocks.GRASS_BLOCK);
            this.d.tree(x + g[0] + 2, z - g[1] - 2, 5, Blocks.CHERRY_LOG, Blocks.CHERRY_LEAVES, 3);
        }
        // it gets thinner as it goes up, and turns a little
        for (int y = 0; y < TOP; y++) {
            double rad = 8.5 - 4.6 * Math.pow(y / (double) TOP, 0.75), turn = y * 0.018;
            boolean plate = y % 5 == 0;
            for (int a = -9; a <= 9; a++) {
                for (int b = -9; b <= 9; b++) {
                    double u = a * Math.cos(turn) + b * Math.sin(turn), v = -a * Math.sin(turn) + b * Math.cos(turn), q = Math.pow(Math.pow(Math.abs(u), 4) + Math.pow(Math.abs(v), 4), 0.25);
                    if (q > rad) {
                        continue;
                    }
                    boolean e = q > rad - 1.05;
                    Block k = !e ? plate ? Blocks.LIGHT_GRAY_CONCRETE : y % 5 == 4 && q > rad - 2.1 && Math.floorMod((a * 31 + b * 17) / 40 + y * 7 + (a > 0 ? 3 : 0) + (b > 0 ? 5 : 0), 9) < 5 ? y % 3 == 0 ? Blocks.SEA_LANTERN : Blocks.OCHRE_FROGLIGHT : y % 5 == 4 && (a + 10) % 4 == 0 && (b + 10) % 4 == 0 ? Blocks.SEA_LANTERN : Blocks.AIR : Math.abs(Math.abs(u) - Math.abs(v)) < 1.3 ? Blocks.QUARTZ_BLOCK : plate ? Blocks.QUARTZ_BLOCK : Blocks.LIGHT_BLUE_STAINED_GLASS;
                    this.d.put(cx + a, y, cz + b, k);
                }
            }
        }
        // the lift goes up through the middle
        for (int y = 1; y <= TOP; y++) {
            for (int a = -1; a <= 1; a++) {
                for (int b = -1; b <= 1; b++) {
                    this.d.put(cx + a, y, cz + b, a == 0 && b == 0 ? y % 6 == 5 ? Blocks.SEA_LANTERN : Blocks.QUARTZ_PILLAR : a != 0 && b != 0 ? Blocks.QUARTZ_BLOCK : Blocks.GLASS);
                }
            }
        }
        cabin(cx, 1, cz);
        entrance(cx, cz + 8, 1, Direction.SOUTH, Blocks.QUARTZ_SLAB);
        this.d.box(cx - 1, 1, cz + 2, cx + 1, 3, cz + 8, Blocks.AIR);
        // the room at the top, with glass all round, and the open deck over it
        for (int a = -10; a <= 10; a++) {
            for (int b = -10; b <= 10; b++) {
                double q = Math.sqrt(a * a + b * b);
                if (q <= 10.3) {
                    this.d.put(cx + a, TOP, cz + b, q > 9.3 ? Blocks.QUARTZ_BLOCK : (a + b & 1) == 0 ? Blocks.POLISHED_BLACKSTONE : Blocks.BLACK_CONCRETE);
                    for (int y = 1; y <= 4; y++) {
                        this.d.put(cx + a, TOP + y, cz + b, q > 9.3 ? y == 4 ? Blocks.QUARTZ_BLOCK : Blocks.GLASS : Blocks.AIR);
                    }
                    this.d.put(cx + a, TOP + 5, cz + b, q > 9.3 ? Blocks.OCHRE_FROGLIGHT : q < 2 ? Blocks.QUARTZ_BLOCK : Blocks.SMOOTH_QUARTZ);
                    if (q > 9.3) {
                        this.d.put(cx + a, TOP - 1, cz + b, Blocks.PEARLESCENT_FROGLIGHT);
                    }
                }
            }
        }
        cabin(cx, TOP + 1, cz);
        this.d.spot("lift.needle.0", cx, 1, cz, 0);
        this.d.spot("lift.needle.0.out", cx, 1, cz + 3, 0);
        this.d.spot("lift.needle.1", cx, TOP + 1, cz, 0);
        this.d.spot("lift.needle.1.out", cx, TOP + 1, cz + 3, 0);
        for (int[] t : new int[][] { { -6, 2 }, { 6, 2 }, { -4, -5 }, { 4, -5 } }) {
            this.d.table(cx + t[0], TOP + 1, cz + t[1]);
            this.d.put(cx + t[0] - 1, TOP + 1, cz + t[1], Draw.stair(Blocks.CRIMSON_STAIRS, Direction.WEST, false));
            this.d.put(cx + t[0] + 1, TOP + 1, cz + t[1], Draw.stair(Blocks.CRIMSON_STAIRS, Direction.EAST, false));
        }
        // candles all along the glass, except where somebody will want to stand
        for (int i = 0; i < 20; i++) {
            double t = i * Math.PI / 10;
            int a = (int) Math.round(Math.sin(t) * 8.3), b = (int) Math.round(Math.cos(t) * 8.3);
            if (b < 5) {
                this.d.put(cx + a, TOP + 1, cz + b, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true));
            }
        }
        for (int[] l : new int[][] { { 4, 3 }, { -4, 3 }, { 0, 6 }, { 5, -3 }, { -5, -3 }, { 0, -6 } }) {
            glow(cx + l[0], TOP + 3, cz + l[1], 13);
        }
        for (int[] l : new int[][] { { 5, 5 }, { -5, 5 }, { 5, -5 }, { -5, -5 }, { 0, 7 }, { 0, -7 } }) {
            this.d.put(cx + l[0], TOP + 4, cz + l[1], Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        for (int y = TOP + 6; y < TOP + 22; y++) {
            this.d.put(cx, y, cz, y < TOP + 12 ? Blocks.QUARTZ_PILLAR : Blocks.END_ROD);
            if (y < TOP + 9) {
                for (Direction o : Direction.Plane.HORIZONTAL) {
                    this.d.put(cx + o.getStepX(), y, cz + o.getStepZ(), Blocks.QUARTZ_BLOCK);
                }
            }
        }
        this.d.put(cx, TOP + 22, cz, Blocks.REDSTONE_BLOCK);
        this.d.spot("needle", cx, TOP + 1, cz + 7, 0);
        this.d.spot("juno.city", cx - 2, TOP + 1, cz - 6, 0);
        this.d.spot("cass.city", cx + 6, TOP + 1, cz - 2, -90);
    }

    /** Step in, and it goes. */
    private void cabin(int x, int y, int z) {
        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                boolean in = a == 0 && b >= 0;
                for (int h = 0; h < 3; h++) {
                    this.d.put(x + a, y + h, z + b, in && h < 2 ? Blocks.AIR : in ? b == 0 ? Blocks.SEA_LANTERN : Blocks.GOLD_BLOCK : a != 0 && b == 1 ? Blocks.QUARTZ_PILLAR : Blocks.GLASS);
                }
            }
        }
        this.d.put(x, y - 1, z, Blocks.OCHRE_FROGLIGHT);
        this.d.put(x, y - 1, z + 1, Blocks.GOLD_BLOCK);
    }

    private void mall(int x, int z) {
        ground(x, z, Blocks.SMOOTH_STONE);
        tower(x + 1, z - 20, 27, 19, 0, 15, TEAL);
        roof(x + 1, z - 20, 27, 19, 15, 2);
        tower(x + 4, z - 18, 11, 11, 15, 27, STEEL);
        roof(x + 4, z - 18, 11, 11, 42, 0);
        screen(x + 9, 5, z - 1, 13, 10, Direction.SOUTH, 2);
        entrance(x + 14, z - 2, 2, Direction.SOUTH, Blocks.QUARTZ_SLAB);
        this.d.box(x + 9, 5, z - 2, x + 21, 14, z - 2, Blocks.BLACK_CONCRETE);
        for (int a = x + 4; a < x + 26; a += 7) {
            this.d.box(a, 1, z - 15, a + 2, 2, z - 13, Blocks.WHITE_CONCRETE);
            this.d.put(a + 1, 3, z - 14, leaves(Blocks.FLOWERING_AZALEA_LEAVES));
        }
    }

    private void fair(int x, int z) {
        for (int a = x; a < x + WIDE; a++) {
            for (int b = z - DEEP + 1; b <= z; b++) {
                this.d.put(a, 0, b, this.r.nextInt(6) == 0 ? Blocks.COARSE_DIRT : this.r.nextInt(3) == 0 ? Blocks.DIRT_PATH : Blocks.GRASS_BLOCK);
            }
        }
        // the wheel: it's as high as a house of eight floors
        int cx = x + 14, cz = z - 13, cy = 18, rad = 15;
        for (int s : new int[] { -2, 2 }) {
            for (int i = 0; i <= cy; i++) {
                int o = Math.round((cy - i) * 0.42f);
                this.d.put(cx - o, i, cz + s, Blocks.WHITE_CONCRETE);
                this.d.put(cx + o, i, cz + s, Blocks.WHITE_CONCRETE);
            }
        }
        for (int s : new int[] { -1, 1 }) {
            for (int i = 0; i < 180; i++) {
                double a = i * Math.PI / 90;
                int px = cx + (int) Math.round(Math.cos(a) * rad), py = cy + (int) Math.round(Math.sin(a) * rad);
                this.d.put(px, py, cz + s, i / 7 % 2 == 0 ? Blocks.PEARLESCENT_FROGLIGHT : Blocks.PINK_CONCRETE);
            }
            for (int k = 0; k < 12; k++) {
                double a = k * Math.PI / 6 + Math.PI / 12;
                for (int q = 2; q < rad; q++) {
                    this.d.put(cx + (int) Math.round(Math.cos(a) * q), cy + (int) Math.round(Math.sin(a) * q), cz + s, q % 4 == 0 ? Blocks.SEA_LANTERN : Blocks.WHITE_CONCRETE);
                }
            }
        }
        this.d.box(cx, cy, cz - 2, cx, cy, cz + 2, Blocks.GOLD_BLOCK);
        Block[] c = { Blocks.RED_CONCRETE, Blocks.YELLOW_CONCRETE, Blocks.LIGHT_BLUE_CONCRETE, Blocks.LIME_CONCRETE };
        for (int k = 0; k < 12; k++) {
            double a = k * Math.PI / 6 + Math.PI / 2;
            int px = cx + (int) Math.round(Math.cos(a) * rad), py = cy + (int) Math.round(Math.sin(a) * rad) - 3;
            Block b = c[k % 4];
            this.d.box(px - 1, py, cz - 1, px + 1, py, cz + 1, b);
            for (int[] q : new int[][] { { -1, -1 }, { 1, -1 }, { -1, 1 }, { 1, 1 } }) {
                this.d.put(px + q[0], py + 1, cz + q[1], Blocks.IRON_BARS);
            }
            if (k == 0) {
                // the one at the very top has room for two
                this.d.box(px - 2, py, cz - 2, px + 2, py, cz + 2, b);
                this.d.box(px - 2, py + 1, cz - 2, px + 2, py + 5, cz + 2, Blocks.AIR);
                for (int e = -2; e <= 2; e++) {
                    for (int[] q : new int[][] { { e, -2 }, { e, 2 }, { -2, e }, { 2, e } }) {
                        this.d.put(px + q[0], py + 1, cz + q[1], Blocks.IRON_BARS);
                    }
                }
                this.d.put(px, py + 5, cz, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
                this.d.box(px - 2, py + 6, cz - 2, px + 2, py + 6, cz + 2, b);
                this.d.put(px + 1, py, cz + 1, Blocks.OCHRE_FROGLIGHT);
                this.d.spot("wheel", px, py + 1, cz, 40);
                this.d.spot("lift.wheel.1", px + 1, py + 1, cz + 1, 0);
                this.d.spot("lift.wheel.1.out", px - 0.6f, py + 1, cz - 0.6f, 0);
            }
        }
        for (int s = 0; s < 4; s++) {
            int a = x + 2 + s * 7;
            this.d.box(a, 1, z - 1, a + 3, 1, z - 1, Blocks.SPRUCE_PLANKS);
            for (int q : new int[] { a, a + 3 }) {
                this.d.box(q, 2, z - 1, q, 3, z - 1, Blocks.SPRUCE_FENCE);
            }
            for (int q = a; q <= a + 3; q++) {
                this.d.box(q, 4, z - 2, q, 4, z, q % 2 == 0 ? Blocks.WHITE_WOOL : new Block[] { Blocks.RED_WOOL, Blocks.BLUE_WOOL, Blocks.GREEN_WOOL, Blocks.PURPLE_WOOL }[s]);
            }
            this.d.put(a + 1, 2, z - 1, new Block[] { Blocks.TARGET, Blocks.CAKE, Blocks.PUMPKIN, Blocks.NOTE_BLOCK }[s]);
            this.d.put(a + 2, 3, z - 1, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        // where you get on
        this.d.box(cx - 1, 0, z - 8, cx + 1, 0, z - 6, Blocks.WHITE_CONCRETE);
        this.d.put(cx, 0, z - 7, Blocks.OCHRE_FROGLIGHT);
        for (int s = -2; s <= 2; s += 4) {
            this.d.box(cx + s, 1, z - 8, cx + s, 3, z - 8, Blocks.PINK_CONCRETE);
            this.d.put(cx + s, 4, z - 8, Blocks.PEARLESCENT_FROGLIGHT);
        }
        this.d.spot("lift.wheel.0", cx, 1, z - 7, 0);
        this.d.spot("lift.wheel.0.out", cx, 1, z - 4, 0);
        this.d.spot("fair", cx, 1, z - 4, 180);
    }

    private void park(int x, int z) {
        ground(x, z, Blocks.GRASS_BLOCK);
        int cx = x + 17, cz = z - 12;
        for (int a = x; a < x + WIDE; a++) {
            for (int b = z - DEEP + 1; b <= z; b++) {
                double q = Math.pow((a - cx) / 8.5, 2) + Math.pow((b - cz) / 6.0, 2) + 0.12 * Math.sin(a * 0.9) + 0.10 * Math.cos(b * 1.1);
                if (q < 1) {
                    this.d.put(a, 0, b, Blocks.WATER);
                    this.d.put(a, -1, b, q < 0.6 ? Blocks.WATER : Blocks.SAND);
                    this.d.put(a, -2, b, Blocks.CLAY);
                    if (this.r.nextInt(11) == 0) {
                        this.d.put(a, 1, b, Blocks.LILY_PAD);
                    }
                } else if (q < 1.5) {
                    this.d.put(a, 0, b, this.r.nextInt(3) == 0 ? Blocks.GRAVEL : Blocks.DIRT_PATH);
                } else if (this.r.nextInt(4) == 0) {
                    this.d.put(a, 1, b, new Block[] { Blocks.OXEYE_DAISY, Blocks.PINK_TULIP, Blocks.GRASS, Blocks.GRASS, Blocks.AZURE_BLUET }[this.r.nextInt(5)]);
                }
            }
        }
        for (int[] t : new int[][] { { 3, 3 }, { 4, 19 }, { 12, 2 }, { 26, 3 }, { 26, 20 }, { 14, 20 } }) {
            boolean p = this.r.nextInt(3) > 0;
            this.d.tree(x + t[0], z - t[1], 5 + this.r.nextInt(2), p ? Blocks.CHERRY_LOG : Blocks.OAK_LOG, p ? Blocks.CHERRY_LEAVES : Blocks.OAK_LEAVES, 3);
        }
        // a bandstand
        int bx = x + 4, bz = z - 11;
        for (int a = -3; a <= 3; a++) {
            for (int b = -3; b <= 3; b++) {
                double q = Math.sqrt(a * a + b * b);
                if (q < 3.6) {
                    this.d.put(bx + a, 1, bz + b, Blocks.SMOOTH_QUARTZ_SLAB);
                    this.d.put(bx + a, 5, bz + b, Blocks.LIGHT_BLUE_CONCRETE);
                    if (q < 2.3) {
                        this.d.put(bx + a, 6, bz + b, Blocks.LIGHT_BLUE_CONCRETE);
                    }
                }
            }
        }
        for (int[] p : new int[][] { { -3, -1 }, { -3, 1 }, { 3, -1 }, { 3, 1 }, { -1, -3 }, { 1, -3 }, { -1, 3 }, { 1, 3 } }) {
            this.d.box(bx + p[0], 2, bz + p[1], bx + p[0], 4, bz + p[1], Blocks.BIRCH_FENCE);
        }
        this.d.put(bx, 4, bz, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        this.d.spot("park", bx, 1.5f, bz, -90);
    }

    static final int TANK = 10;

    private void aquarium(int x, int z) {
        ground(x, z, Blocks.PRISMARINE_BRICKS);
        int x1 = x + WIDE - 1, z0 = z - DEEP + 1;
        // all of it is one tank, and you walk through the middle of it
        for (int a = x; a <= x1; a++) {
            for (int b = z0; b <= z - 3; b++) {
                boolean e = a == x || a == x1 || b == z0 || b == z - 3;
                for (int y = 1; y <= TANK; y++) {
                    Block k = e ? y == TANK || a == x && (b == z0 || b == z - 3) || a == x1 && (b == z0 || b == z - 3) ? Blocks.DARK_PRISMARINE : (a + b) % 7 == 0 ? Blocks.DARK_PRISMARINE : Blocks.GLASS : y == TANK ? Blocks.BLUE_STAINED_GLASS : y == 1 ? this.r.nextInt(5) == 0 ? Blocks.GRAVEL : Blocks.SAND : Blocks.WATER;
                    this.d.put(a, y, b, k);
                }
                if (!e && this.r.nextInt(6) == 0) {
                    int h = 1 + this.r.nextInt(5);
                    if (this.r.nextBoolean()) {
                        for (int y = 2; y < 2 + h; y++) {
                            this.d.put(a, y, b, y == 1 + h ? Blocks.KELP : Blocks.KELP_PLANT);
                        }
                    } else {
                        this.d.put(a, 2, b, new Block[] { Blocks.BRAIN_CORAL_BLOCK, Blocks.TUBE_CORAL_BLOCK, Blocks.HORN_CORAL_BLOCK, Blocks.BUBBLE_CORAL_BLOCK, Blocks.FIRE_CORAL_BLOCK }[this.r.nextInt(5)]);
                    }
                } else if (!e && this.r.nextInt(40) == 0) {
                    this.d.put(a, 1, b, Blocks.SEA_LANTERN);
                }
            }
        }
        // the tunnel
        int t = z - 11;
        for (int a = x; a <= x1; a++) {
            for (int b = -3; b <= 3; b++) {
                for (int y = 0; y <= 5; y++) {
                    boolean in = Math.abs(b) <= 2 && y >= 1 && y <= 4 && !(Math.abs(b) == 2 && y == 4);
                    this.d.put(a, y, t + b, in ? Blocks.AIR : y == 0 ? Math.abs(b) == 3 ? Blocks.DARK_PRISMARINE : a % 6 == 0 && b == 0 ? Blocks.SEA_LANTERN : Blocks.DARK_PRISMARINE : Blocks.GLASS);
                }
            }
        }
        text("SEALIFE", x + 1, TANK + 1, z - 3, Direction.SOUTH, Blocks.SEA_LANTERN, 0);
        this.d.box(x, 1, z - 2, x1, 1, z - 2, Blocks.AIR);
        for (int a = x + 2; a < x1; a += 6) {
            glow(a, 3, t, 9);
        }
        this.d.spot("aquarium", x + 14, 1, t, 180);
        this.d.spot("tank", x + 14, 6, z0 + 5, 0);
    }

    private void flats(int x, int z) {
        ground(x, z, Blocks.POLISHED_ANDESITE);
        tower(x + 1, z - 9, 11, 9, 0, 32, STEEL);
        roof(x + 1, z - 9, 11, 9, 32, 2);
        tower(x + 16, z - 9, 12, 9, 0, 40, DARK);
        roof(x + 16, z - 9, 12, 9, 40, 1);
        tower(x + 7, z - 22, 14, 9, 0, 50, GLASS);
        roof(x + 7, z - 22, 14, 9, 50, 0);
        entrance(x + 6, z - 1, 1, Direction.SOUTH, Blocks.SMOOTH_STONE_SLAB);
        entrance(x + 21, z - 1, 1, Direction.SOUTH, Blocks.SMOOTH_STONE_SLAB);
        entrance(x + 14, z - 14, 1, Direction.SOUTH, Blocks.SMOOTH_STONE_SLAB);
        for (int a = x + 13; a <= x + 14; a++) {
            this.d.put(a, 1, z - 3, leaves(Blocks.FLOWERING_AZALEA_LEAVES));
        }
        // the way down to the trains
        this.d.box(x + 24, 1, z - 14, x + 27, 1, z - 14, Blocks.POLISHED_BLACKSTONE_WALL);
        text("M", x + 24, 2, z - 14, Direction.SOUTH, Blocks.SHROOMLIGHT, 0);
    }

    // ------------------------------------------------------------------ round the edge: the city doesn't just stop

    /** A tower with a shop at the bottom of it and a sign down its side. x, z is its north-west corner. */
    private void rise(int x, int z, int w, int dp, int h, Skin k, int top, Direction f, String sign, Block light) {
        tower(x, z, w, dp, 0, h, k);
        roof(x, z, w, dp, h, top);
        boolean ew = f.getAxis() == Direction.Axis.X;
        int fx = f == Direction.EAST ? x + w - 1 : x, fz = f == Direction.SOUTH ? z + dp - 1 : z, len = ew ? dp : w;
        Block[] cloth = { Blocks.RED_WOOL, Blocks.YELLOW_WOOL, Blocks.CYAN_WOOL, Blocks.PINK_WOOL, Blocks.LIME_WOOL, Blocks.ORANGE_WOOL };
        Block c = cloth[this.r.nextInt(6)];
        for (int i = 0; i < len; i++) {
            int px = ew ? fx : x + i, pz = ew ? z + i : fz;
            boolean door = Math.abs(i - len / 2) <= 1;
            for (int y = 1; y <= 3; y++) {
                this.d.put(px, y, pz, door && y < 3 ? Blocks.AIR : i % 5 == 0 ? Blocks.POLISHED_BLACKSTONE : Blocks.GLASS);
            }
            this.d.put(px + f.getStepX(), 4, pz + f.getStepZ(), i % 2 == 0 ? c : Blocks.WHITE_WOOL);
        }
        if (!sign.isEmpty()) {
            int from = Math.min(h - 2, 6 + sign.length() * 6);
            if (ew) {
                down(sign, fx + f.getStepX(), from, f == Direction.EAST ? z + dp / 2 + 1 : z + dp / 2 - 1, f, light);
            } else {
                down(sign, x + w / 2 - 1, from, fz + f.getStepZ(), f, light);
            }
        }
    }

    private void west(int z, int i) {
        int x = WEST;
        this.d.box(x, 0, z - DEEP + 1, x + RIM - 1, 0, z, Blocks.POLISHED_ANDESITE);
        switch (i) {
            case 0 -> {
                rise(x + 4, z - 9, 14, 10, 34, STONE, 2, Direction.EAST, "TEA", Blocks.VERDANT_FROGLIGHT);
                rise(x + 2, z - 22, 16, 11, 52, STEEL, 1, Direction.EAST, "", null);
            }
            case 1 -> {
                rise(x + 1, z - 21, 17, 19, 64, GLASS, 0, Direction.EAST, "", null);
                tower(x + 4, z - 18, 11, 13, 64, 12, GLASS);
                roof(x + 4, z - 18, 11, 13, 76, 1);
            }
            default -> {
                rise(x + 3, z - 10, 15, 11, 28, BRICK, 2, Direction.EAST, "JAZZ", Blocks.PEARLESCENT_FROGLIGHT);
                rise(x + 5, z - 22, 13, 10, 40, DARK, 1, Direction.EAST, "", null);
            }
        }
    }

    private void east(int z, int i) {
        int x = EAST - RIM + 1;
        this.d.box(x, 0, z - DEEP + 1, x + RIM - 1, 0, z, Blocks.POLISHED_ANDESITE);
        switch (i) {
            case 0 -> {
                rise(x + 1, z - 10, 14, 11, 30, ROSE, 2, Direction.WEST, "BOOKS", Blocks.OCHRE_FROGLIGHT);
                rise(x + 1, z - 22, 17, 11, 46, TEAL, 0, Direction.WEST, "", null);
            }
            case 1 -> {
                rise(x + 1, z - 9, 15, 10, 58, DARK, 1, Direction.WEST, "", null);
                rise(x + 1, z - 22, 13, 11, 38, STONE, 2, Direction.WEST, "NOODLE", Blocks.OCHRE_FROGLIGHT);
            }
            default -> rise(x + 1, z - 21, 16, 19, 70, STEEL, 0, Direction.WEST, "", null);
        }
    }

    private void north(int x, int i) {
        int z = NORTH;
        this.d.box(x, 0, z, x + WIDE - 1, 0, z + RIM - 1, Blocks.POLISHED_ANDESITE);
        switch (i) {
            case 0 -> {
                rise(x, z + 4, 13, 14, 44, TEAL, 1, Direction.SOUTH, "", null);
                rise(x + 15, z + 6, 14, 12, 30, BRICK, 2, Direction.SOUTH, "LATE", Blocks.PEARLESCENT_FROGLIGHT);
            }
            case 1 -> {
                rise(x + 2, z + 2, 25, 16, 26, STONE, 3, Direction.SOUTH, "", null);
                tower(x + 6, z + 4, 17, 11, 26, 38, STONE);
                roof(x + 6, z + 4, 17, 11, 64, 1);
            }
            case 2 -> {
                rise(x, z + 3, 14, 15, 60, DARK, 0, Direction.SOUTH, "", null);
                rise(x + 16, z + 5, 13, 13, 48, GLASS, 1, Direction.SOUTH, "", null);
            }
            default -> {
                rise(x, z + 6, 12, 12, 32, ROSE, 2, Direction.SOUTH, "VINYL", Blocks.VERDANT_FROGLIGHT);
                rise(x + 14, z + 2, 15, 16, 54, STEEL, 1, Direction.SOUTH, "", null);
            }
        }
    }

    /** Where the trains come out from, and where they go in again. The road goes on underneath. */
    private void station(int x) {
        int z = ST[1], x1 = x + RIM - 1;
        for (int a = x; a <= x1; a++) {
            for (int b = z - 7; b <= z + 7; b++) {
                boolean side = Math.abs(b - z) == 7;
                this.d.put(a, RAIL - 2, b, Blocks.LIGHT_GRAY_CONCRETE);
                for (int y = RAIL - 1; y <= RAIL + 9; y++) {
                    boolean top = y == RAIL + 9, end = (a == x || a == x1) && (Math.abs(b - z) > 3 || y > RAIL + 5);
                    this.d.put(a, y, b, top ? (a & 3) == 0 ? Blocks.WHITE_CONCRETE : Blocks.LIGHT_BLUE_STAINED_GLASS : side || end ? (a + b & 3) == 0 ? Blocks.WHITE_CONCRETE : Blocks.CYAN_STAINED_GLASS : y == RAIL - 1 ? Math.abs(b - z) > 2 ? Blocks.SMOOTH_STONE : Blocks.LIGHT_GRAY_CONCRETE : y == RAIL && b == z ? Blocks.IRON_BLOCK : Blocks.AIR);
                }
                if (side && (a & 3) == 0) {
                    this.d.box(a, 1, b, a, RAIL - 3, b, Blocks.LIGHT_GRAY_CONCRETE);
                } else if (!side && a % 5 == 0 && Math.abs(b - z) == 4) {
                    this.d.put(a, RAIL + 8, b, Blocks.SEA_LANTERN);
                }
            }
        }
        boolean w = x == WEST;
        text("BAY LINE", w ? x1 + 1 : x - 1, RAIL + 11, w ? z + 15 : z - 15, w ? Direction.EAST : Direction.WEST, Blocks.SEA_LANTERN, 0);
        for (int b = z - 7; b <= z + 7; b++) {
            this.d.put(w ? x1 : x, RAIL + 10, b, Blocks.WHITE_CONCRETE);
        }
    }

    static boolean in(int x, int z) {
        return x >= WEST && x <= EAST && z >= NORTH && z <= SOUTH;
    }
}
