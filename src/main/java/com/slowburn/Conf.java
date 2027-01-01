package com.slowburn;

import net.minecraftforge.common.ForgeConfigSpec;

public final class Conf {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue LETTER, PLAYERS, CITY, VISITS, REAL, WALL, HEAT;
    public static final ForgeConfigSpec.IntValue CROWD, CARS;
    public static final ForgeConfigSpec.DoubleValue PACE, TALK, EVERY;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        LETTER = b.comment("Everybody new is given the letter that leads to the town").define("letter", true);
        PLAYERS = b.comment("Players can dance with, hug, kiss and marry each other, if both of them say yes").define("betweenPlayers", true);
        CITY = b.comment("A new town grows into a city by itself. For a town that's already there: /slowburn city").define("city", true);
        VISITS = b.comment("People come up to you by themselves, to talk, or to ask you out").define("visits", true);
        EVERY = b.comment("About how many minutes there are between one of them and the next").defineInRange("visitsEvery", 4.0, 0.5, 120.0);
        CROWD = b.comment("How many people walk about near a player in the city").defineInRange("crowd", 44, 0, 120);
        CARS = b.comment("How many cars drive about near a player in the city").defineInRange("cars", 14, 0, 40);
        PACE = b.comment("How fast people fall for you (2 is twice as fast)").defineInRange("pace", 1.6, 0.1, 10.0);
        TALK = b.comment("How fast people talk (2 is twice as fast)").defineInRange("talkSpeed", 1.0, 0.3, 5.0);
        REAL = b.comment("In a kiss, a dance or a dress you have the shape of a person too, in the colours of your own skin. If not, you're made of blocks").define("realPlayers", true);
        WALL = b.comment("They know that there's somebody on the other side of the screen: they hold you, put a hand on the glass, and notice things like the time where you are").define("throughTheGlass", true);
        HEAT = b.comment("A meter at the left side of the screen shows how hot it is between you").define("heatMeter", true);
        SPEC = b.build();
    }

    private Conf() {
    }
}
