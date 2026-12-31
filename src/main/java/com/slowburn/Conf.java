package com.slowburn;

import net.minecraftforge.common.ForgeConfigSpec;

public final class Conf {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue LETTER, PLAYERS;
    public static final ForgeConfigSpec.DoubleValue PACE, TALK;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        LETTER = b.comment("Everybody new is given the letter that leads to the town").define("letter", true);
        PLAYERS = b.comment("Players can dance with, hug, kiss and marry each other, if both of them say yes").define("betweenPlayers", true);
        PACE = b.comment("How fast people fall for you (2 is twice as fast)").defineInRange("pace", 1.6, 0.1, 10.0);
        TALK = b.comment("How fast people talk (2 is twice as fast)").defineInRange("talkSpeed", 1.0, 0.3, 5.0);
        SPEC = b.build();
    }

    private Conf() {
    }
}
