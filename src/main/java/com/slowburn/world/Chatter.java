package com.slowburn.world;

import com.slowburn.SlowBurn;
import com.slowburn.love.Bond;
import com.slowburn.love.Hearts;
import com.slowburn.person.Who;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** What strangers say, to you or about you. It's written in data/slowburn/crowd.txt. */
public final class Chatter {
    private static Map<String, List<String>> all;
    private static final Map<UUID, Long> LAST = new HashMap<>();
    private static final java.util.ArrayDeque<String> BEFORE = new java.util.ArrayDeque<>();

    private static List<String> of(String kind) {
        if (all == null) {
            all = new HashMap<>();
            try (InputStream in = Chatter.class.getResourceAsStream("/data/slowburn/crowd.txt"); BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String l;
                List<String> now = new ArrayList<>();
                while ((l = r.readLine()) != null) {
                    l = l.trim();
                    if (l.startsWith("==")) {
                        all.put(l.substring(2).trim(), now = new ArrayList<>());
                    } else if (!l.isEmpty() && !l.startsWith("#")) {
                        now.add(l);
                    }
                }
            } catch (IOException | RuntimeException e) {
                SlowBurn.LOG.error("Nobody in the street has anything to say", e);
            }
        }
        return all.getOrDefault(kind, List.of());
    }

    /** Which of the things that could be said fits what's known about this player. */
    private static String about(ServerPlayer p, String kind, RandomSource r) {
        Hearts.Heart h = Hearts.of(p);
        Who own = h.own();
        int n = 0;
        for (Who w : Who.values()) {
            n += h.with(w).together() ? 1 : 0;
        }
        long t = p.level().getDayTime() % 24000;
        List<String> l = new ArrayList<>(of(kind.isEmpty() ? p.level().isRaining() && r.nextInt(3) == 0 ? "rain" : t > 13000 && t < 23000 ? "night" : "day" : kind));
        if (kind.isEmpty() && !h.young && r.nextInt(3) == 0) {
            if (n > 1) {
                l = of("affair");
            } else if (own != null) {
                l = of(h.with(own).state == Bond.State.MARRIED ? "married" : "couple");
            }
        }
        if (l.isEmpty()) {
            return null;
        }
        // not what the last few people have said
        List<String> fresh = new ArrayList<>(l);
        fresh.removeAll(BEFORE);
        String s = fresh.isEmpty() ? l.get(r.nextInt(l.size())) : fresh.get(r.nextInt(fresh.size()));
        BEFORE.remove(s);
        BEFORE.addLast(s);
        if (BEFORE.size() > 16) {
            BEFORE.removeFirst();
        }
        Who other = own;
        for (Who w : Who.values()) {
            if (w != own && h.with(w).together()) {
                other = w;
            }
        }
        return own == null ? s : s.replace("{own}", own.first()).replace("{other}", other.first());
    }

    /** You've stopped them. */
    static void say(ServerPlayer p, Passer w) {
        String s = about(p, "", p.getRandom());
        if (s != null) {
            tell(p, s, 0xD8D2DA);
        }
    }

    /** Overheard, now and then. */
    static void passing(ServerPlayer p, Passer w, String kind) {
        long now = p.level().getGameTime(), last = LAST.getOrDefault(p.getUUID(), -9999L);
        if (now - last < (kind.isEmpty() ? 900 : 260) || p.getRandom().nextInt(3) > 0) {
            return;
        }
        String s = about(p, kind, p.getRandom());
        if (s != null) {
            LAST.put(p.getUUID(), now);
            tell(p, s, 0xA9A3AE);
        }
    }

    private static void tell(ServerPlayer p, String s, int colour) {
        boolean act = s.startsWith("*");
        p.sendSystemMessage(Component.literal(act ? s : "Somebody: \"" + s + "\"").withStyle(Style.EMPTY.withColor(colour).withItalic(act)));
    }

    public static void clear() {
        LAST.clear();
        BEFORE.clear();
    }

    private Chatter() {
    }
}
