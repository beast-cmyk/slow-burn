package com.slowburn.love;

import com.slowburn.Conf;
import com.slowburn.Reg;
import com.slowburn.net.Net;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Two players. One asks, and nothing happens unless the other says yes. */
public final class Two {
    private record Offer(UUID from, UUID to, String what, long until) {
    }

    private record Plan(ServerPlayer a, ServerPlayer b, String clip, int left) {
    }

    private static final String[][] WAYS = { { "hands", "Take their hands", "would like to hold your hands" }, { "dance", "Ask for a dance", "asks you for this dance" }, { "hug.long", "Hold them", "would like to hold you" }, { "lean", "Sit down together", "would like to sit with you" },
            { "kiss.first", "Ask for a kiss", "would like to kiss you" }, { "kneel", "Go down on one knee", "is on one knee, with a ring, and it's you they're looking at" } };
    /** Who a player is about to ask something. */
    private static final Map<UUID, UUID> ASKING = new HashMap<>();
    private static final Map<UUID, Offer> OFFERS = new HashMap<>();
    private static final List<Plan> PLANS = new ArrayList<>();

    static ItemStack item(String id) {
        ResourceLocation r = new ResourceLocation(id);
        return new ItemStack(BuiltInRegistries.ITEM.get(r));
    }

    /** Sneaking and an empty hand, or a ring. */
    public static boolean begin(ServerPlayer p, ServerPlayer other) {
        if (!Conf.PLAYERS.get() || Talk.of(p) != null || Duo.busy(p) || Duo.busy(other) || Talk.of(other) != null || Hearts.of(p).young || Hearts.of(other).young) {
            return false;
        }
        ASKING.put(p.getUUID(), other.getUUID());
        Talk.say(p, Component.literal("* You turn to " + other.getGameProfile().getName() + ".").withStyle(Talk.style(Talk.GREY, true)));
        CompoundTag t = new CompoundTag();
        int n = 0;
        for (String[] w : WAYS) {
            if (w[0].equals("kneel") && !p.getMainHandItem().is(Reg.RING.get())) {
                continue;
            }
            n++;
            option(p, n, w[1] + ".");
        }
        t.putInt("n", n);
        Net.to(p, "ask", t);
        return true;
    }

    private static void option(ServerPlayer p, int n, String s) {
        MutableComponent c = Component.literal("  [" + n + "] ").withStyle(Talk.style(0xFF9DB6, false).withBold(true)).append(Component.literal(s).withStyle(Talk.style(Talk.PICK, false).withBold(false)));
        Talk.say(p, c.withStyle(k -> k.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/slowburn say " + n))));
    }

    static void pick(ServerPlayer p, int n) {
        long now = p.serverLevel().getGameTime();
        Offer o = OFFERS.remove(p.getUUID());
        if (o != null && now < o.until) {
            Net.to(p, "asked");
            ServerPlayer from = p.server.getPlayerList().getPlayer(o.from);
            if (from == null || from.level() != p.level() || from.distanceToSqr(p) > 36) {
                return;
            }
            if (n != 1) {
                Talk.say(from, Component.literal("* " + p.getGameProfile().getName() + " shakes their head, kindly.").withStyle(Talk.style(Talk.GREY, true)));
                return;
            }
            start(from, p, o.what);
            return;
        }
        UUID to = ASKING.remove(p.getUUID());
        if (to == null || n < 1 || n > WAYS.length) {
            return;
        }
        Net.to(p, "asked");
        ServerPlayer other = p.server.getPlayerList().getPlayer(to);
        if (other == null || other.level() != p.level() || other.distanceToSqr(p) > 36 || n == WAYS.length && !p.getMainHandItem().is(Reg.RING.get())) {
            return;
        }
        String[] w = WAYS[n - 1];
        OFFERS.put(other.getUUID(), new Offer(p.getUUID(), other.getUUID(), w[0], now + 500));
        Talk.say(p, Component.literal("* You ask. You wait.").withStyle(Talk.style(Talk.GREY, true)));
        Talk.say(other, Component.literal("* " + p.getGameProfile().getName() + " " + w[2] + ".").withStyle(Talk.style(Talk.FEEL, true)));
        option(other, 1, "Yes.");
        option(other, 2, "No, thank you.");
        CompoundTag t = new CompoundTag();
        t.putInt("n", 2);
        Net.to(other, "ask", t);
    }

    private static void start(ServerPlayer from, ServerPlayer to, String what) {
        if (Duo.busy(from) || Duo.busy(to)) {
            return;
        }
        int ticks = switch (what) {
            case "kiss.first" -> 255;
            case "kneel" -> 150;
            case "dance" -> 900;
            default -> 500;
        };
        Duo.play(from, to, what, what.equals("dance") ? 1.1f : 0);
        PLANS.add(new Plan(from, to, what, ticks));
        for (ServerPlayer p : new ServerPlayer[] { from, to }) {
            if (what.equals("dance") || what.startsWith("kiss")) {
                CompoundTag t = new CompoundTag();
                t.putString("name", what.equals("dance") ? "waltz" : "tender");
                Net.to(p, "tune", t);
            }
            if (what.startsWith("kiss")) {
                Net.to(p, "swell");
            } else {
                Talk.say(p, Component.translatable("slowburn.leave").withStyle(Talk.style(Talk.GREY, true)));
            }
        }
        if (what.equals("kneel")) {
            from.getMainHandItem().shrink(1);
            Hearts.of(from).partner = to.getUUID();
            Hearts.of(to).partner = from.getUUID();
            Hearts.of(from).wed = true;
            Hearts.of(to).wed = true;
            Component c = Component.literal("♥ " + from.getGameProfile().getName() + " and " + to.getGameProfile().getName() + " are getting married. ♥").withStyle(Talk.style(0xFF9DB6, false));
            from.server.getPlayerList().broadcastSystemMessage(c, false);
        }
    }

    public static void tick() {
        for (int i = PLANS.size() - 1; i >= 0; i--) {
            Plan p = PLANS.remove(i);
            Duo d = Duo.of(p.a);
            boolean on = d != null && d.them == p.b && !p.a.isRemoved() && !p.b.isRemoved();
            if (on && p.left > 0) {
                PLANS.add(new Plan(p.a, p.b, p.clip, p.left - 1));
                continue;
            }
            if (on && p.clip.equals("kneel")) {
                Duo.play(p.a, p.b, "kiss.first", 0);
                PLANS.add(new Plan(p.a, p.b, "kiss.first", 255));
                Talk.fireworks(p.a.serverLevel(), p.a.position());
                continue;
            }
            if (on) {
                d.end();
            }
            CompoundTag t = new CompoundTag();
            t.putString("name", "off");
            Net.to(p.a, "tune", t);
            Net.to(p.b, "tune", t);
        }
    }

    public static void clear() {
        ASKING.clear();
        OFFERS.clear();
        PLANS.clear();
    }

    private Two() {
    }
}
