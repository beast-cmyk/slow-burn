package com.slowburn.love;

import com.slowburn.SlowBurn;
import com.slowburn.person.Who;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** What it's like to be kissed, held or danced with, told step by step. It's written in data/slowburn/moments.txt. */
final class Tell {
    /** One thing to say, so many ticks after it began. */
    record Told(int tick, String text) {
    }

    private record Step(int tick, List<String> ways) {
    }

    private static Map<String, List<Step>> all;
    private static final Map<String, List<String>> OWN = new HashMap<>();
    /** What was said lately isn't said again for a good while. */
    private static final ArrayDeque<String> LATELY = new ArrayDeque<>();
    private static final Random R = new Random();

    private static Map<String, List<Step>> all() {
        if (all != null) {
            return all;
        }
        all = new HashMap<>();
        OWN.clear();
        try (InputStream in = Tell.class.getResourceAsStream("/data/slowburn/moments.txt"); BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String l, name = "";
            Step now = null;
            while ((l = r.readLine()) != null) {
                l = l.trim();
                if (l.isEmpty() || l.startsWith("#")) {
                    continue;
                }
                if (l.startsWith("==")) {
                    name = l.substring(2).trim();
                    now = null;
                } else if (l.startsWith("@")) {
                    now = new Step(Integer.parseInt(l.substring(1).trim()), new ArrayList<>());
                    all.computeIfAbsent(name, k -> new ArrayList<>()).add(now);
                } else if (now != null) {
                    now.ways.add(l);
                } else {
                    int c = l.indexOf(':');
                    OWN.computeIfAbsent(name + "." + l.substring(0, c), k -> new ArrayList<>()).add(l.substring(c + 1).trim());
                }
            }
        } catch (IOException | RuntimeException e) {
            SlowBurn.LOG.error("Nobody can say what it's like", e);
        }
        return all;
    }

    private static String pick(List<String> l) {
        List<String> good = new ArrayList<>(l);
        good.removeAll(LATELY);
        if (good.isEmpty()) {
            // all of them have been said: then the one that was longest ago
            for (String s : LATELY) {
                if (l.contains(s)) {
                    good.add(s);
                    break;
                }
            }
        }
        String s = good.get(R.nextInt(good.size()));
        LATELY.remove(s);
        LATELY.addLast(s);
        while (LATELY.size() > 160) {
            LATELY.removeFirst();
        }
        return s;
    }

    /** One way of saying something that has no time of its own. */
    static String one(String moment) {
        List<Step> l = all().get(moment);
        return l == null ? null : pick(l.get(0).ways);
    }

    /** Everything there is to tell about this, for this one of them. */
    static List<Told> of(String moment, Who who, boolean first) {
        List<Told> l = new ArrayList<>();
        List<Step> steps = all().get(moment), once = first ? all().get("kiss.once") : null;
        if (steps == null) {
            return l;
        }
        boolean lips = moment.startsWith("kiss.") && !moment.equals("kiss.slow") && !moment.equals("kiss.yours") && !moment.equals("kiss.hand") && !moment.equals("kiss.forehead") && !moment.equals("kiss.reunion") && !moment.equals("kiss.caught") && !moment.equals("kiss.goodbye"), hold = moment.startsWith("hug"), near = moment.equals("close");
        int n = steps.size(), own = lips ? n < 3 ? R.nextInt(3) == 0 ? 1 : -1 : 2 : hold ? 0 : near ? 1 : -1;
        for (int i = 0; i < n; i++) {
            Step s = steps.get(i);
            List<String> ways = s.ways, mine = null;
            if (once != null && i < once.size() && (i != own)) {
                ways = once.get(i).ways;
            }
            if (i == own && (first || R.nextInt(100) < (hold ? 45 : 70))) {
                mine = OWN.get(who.id() + (hold ? ".hold" : near ? ".near" : ".kiss"));
            } else if (lips && n > 2 && i == n - 1 && R.nextInt(100) < 55) {
                mine = OWN.get(who.id() + ".part");
            }
            if (lips && !first && n > 2 && i > 0 && i != own && R.nextInt(100) < 45) {
                // what it's like on your own lips
                ways = all().get("kiss.felt").get(0).ways;
            }
            l.add(new Told(s.tick, pick(mine == null ? ways : mine)));
        }
        return l;
    }

    private Tell() {
    }
}
