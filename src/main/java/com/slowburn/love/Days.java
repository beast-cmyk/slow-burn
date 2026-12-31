package com.slowburn.love;

import com.slowburn.person.Mood;
import com.slowburn.person.Person;
import com.slowburn.person.Who;
import com.slowburn.world.Town;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** What happens by itself as the days go by: breakfast, letters under the door, somebody waiting up for you. */
public final class Days {
    private static final Map<UUID, Integer> WAITED = new HashMap<>();

    public static void tick(MinecraftServer s) {
        ServerLevel level = s.overworld();
        if (level.getGameTime() % 40 != 0 || !Town.of(level).built) {
            return;
        }
        long t = level.getDayTime() % 24000;
        int today = (int) (level.getDayTime() / 24000);
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (p.level() != level || Talk.of(p) != null || Duo.busy(p)) {
                continue;
            }
            Hearts.Heart h = Hearts.of(p);
            Who own = h.own();
            if (t < 2500 && h.day != today) {
                h.day = today;
                Gossip.morning(level, p, today);
                morning(level, p, h, own, today);
            } else if (own != null && t > 14200 && t < 22500 && WAITED.getOrDefault(p.getUUID(), -1) != today) {
                Person w = Town.find(level, own);
                if (w != null && h.with(own).state == Bond.State.MARRIED && !w.following() && w.distanceToSqr(p) < 64 && w.hasLineOfSight(p)) {
                    WAITED.put(p.getUUID(), today);
                    Talk.run(p, w, "wait");
                }
            }
        }
    }

    private static void morning(ServerLevel level, ServerPlayer p, Hearts.Heart h, Who own, int today) {
        if (own != null && h.with(own).state == Bond.State.MARRIED) {
            Person w = Town.find(level, own);
            if (w != null && w.distanceToSqr(p) < 400) {
                Letters.give(p, own, "morning." + (1 + p.getRandom().nextInt(3)));
                net.minecraft.world.item.ItemStack b = Two.item(new String[] { "minecraft:bread", "minecraft:pumpkin_pie", "minecraft:cookie", "minecraft:baked_potato", "minecraft:honey_bottle" }[p.getRandom().nextInt(5)]);
                b.setCount(b.getMaxStackSize() > 1 ? 3 : 1);
                if (!p.getInventory().add(b)) {
                    p.drop(b, false);
                }
                w.feel(Mood.LOVE);
                Talk.run(p, w, "morning");
            }
            return;
        }
        // somebody you left, or who left you, has written it down after all
        for (Who w : Who.values()) {
            Bond b = h.with(w);
            if (b.state == Bond.State.EX && b.since >= 0 && today - b.since >= 1 && b.flags.add("letter.ex")) {
                Letters.give(p, w, "ex");
                Talk.say(p, net.minecraft.network.chat.Component.translatable("slowburn.underdoor").withStyle(Talk.style(Talk.FEEL, true)));
                return;
            }
            if (b.state == Bond.State.CRUSH && b.love >= 360 && b.talkDay < today - 1 && b.flags.add("letter.crush")) {
                Letters.give(p, w, "crush");
                Talk.say(p, net.minecraft.network.chat.Component.translatable("slowburn.underdoor").withStyle(Talk.style(Talk.FEEL, true)));
                return;
            }
        }
    }

    public static void clear() {
        WAITED.clear();
    }

    private Days() {
    }
}
