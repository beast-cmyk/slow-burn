package com.slowburn.love;

import com.slowburn.SlowBurn;
import com.slowburn.person.Who;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Everything anybody ever says, read from data/slowburn/talk. In those files a scene begins with "==", its name and when it can
 * happen; ":" is said by them, "*" is something they do, "~" something you feel, "!" something that happens, "?" one of your
 * answers with what it does, where it leads and what they say to it, "#" a place to go on from, "->" goes there and "." is the end.
 */
public final class Script {
    public record Line(char kind, String text, String does, String to, String reply) {
        Line(char kind, String text, String does, String to) {
            this(kind, text, does, to, "");
        }
    }

    public static final class Scene {
        public final Who who;
        public final String id;
        public final String[] when;
        public final List<Line> lines = new ArrayList<>();
        public final Map<String, Integer> labels = new HashMap<>();

        Scene(Who who, String id, String[] when) {
            this.who = who;
            this.id = id;
            this.when = when;
        }

        /** What it's one of: talk, flirt, greet. */
        public String pool() {
            int i = this.id.indexOf('.');
            return i < 0 ? this.id : this.id.substring(0, i);
        }

        public int number(String key, int or) {
            for (String w : this.when) {
                if (w.startsWith(key + "=")) {
                    return Integer.parseInt(w.substring(key.length() + 1));
                }
            }
            return or;
        }

        public boolean is(String key) {
            for (String w : this.when) {
                if (w.equals(key)) {
                    return true;
                }
            }
            return false;
        }
    }

    private static List<Scene> all;
    /** Little things only one of them would say, for scenes that everybody shares. */
    private static final Map<String, String> OWN = new HashMap<>();

    public static synchronized List<Scene> all() {
        if (all == null) {
            List<Scene> l = new ArrayList<>();
            read(null, "everyone", l);
            for (Who w : Who.values()) {
                read(w, w.id(), l);
            }
            all = l;
        }
        return all;
    }

    /** The scene of this name: their own if they have one, or everybody's. */
    public static Scene get(Who w, String id) {
        Scene common = null;
        for (Scene s : all()) {
            if (s.id.equals(id)) {
                if (s.who == w) {
                    return s;
                }
                if (s.who == null) {
                    common = s;
                }
            }
        }
        return common;
    }

    public static String own(Who w, String key) {
        all();
        String s = OWN.get(w.id() + "." + key);
        return s != null ? s : OWN.get("everyone." + key);
    }

    /** What anybody would say. */
    public static String common(String key) {
        all();
        return OWN.get("everyone." + key);
    }

    private static void read(Who who, String file, List<Scene> to) {
        try (InputStream in = Script.class.getResourceAsStream("/data/slowburn/talk/" + file + ".txt")) {
            if (in == null) {
                SlowBurn.LOG.error("{} has nothing to say", file);
                return;
            }
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String l;
            Scene s = null;
            while ((l = r.readLine()) != null) {
                l = l.trim();
                if (l.isEmpty() || l.startsWith("//")) {
                    continue;
                }
                if (l.startsWith("==")) {
                    String[] w = l.substring(2).trim().split("\\s+");
                    s = new Scene(who, w[0], java.util.Arrays.copyOfRange(w, 1, w.length));
                    to.add(s);
                } else if (l.startsWith("own ")) {
                    int e = l.indexOf('=');
                    OWN.put(file + "." + l.substring(4, e).trim(), l.substring(e + 1).trim());
                } else if (s != null) {
                    line(s, l);
                }
            }
        } catch (IOException e) {
            SlowBurn.LOG.error("Couldn't read what {} says", file, e);
        }
    }

    private static void line(Scene s, String l) {
        if (l.startsWith("->")) {
            s.lines.add(new Line('>', "", "", l.substring(2).trim()));
            return;
        }
        char k = l.charAt(0);
        String rest = l.substring(1).trim();
        switch (k) {
            case '#' -> s.labels.put(rest, s.lines.size());
            case '?' -> {
                String[] p = rest.split("\\|", -1);
                s.lines.add(new Line('?', p[0].trim(), p.length > 1 ? p[1].trim() : "", p.length > 2 ? p[2].trim() : "", p.length > 3 ? p[3].trim() : ""));
            }
            case ':', '*' -> {
                // one line can hold several things, said and done by turns
                char now = k;
                for (String part : rest.split("//")) {
                    part = part.trim();
                    if (part.startsWith("*") || part.startsWith(":")) {
                        now = part.charAt(0);
                        part = part.substring(1).trim();
                    } else if (now == '*' && part != rest && !s.lines.isEmpty() && !rest.startsWith(part)) {
                        now = ':';
                    }
                    if (!part.isEmpty()) {
                        s.lines.add(new Line(now, part, "", ""));
                    }
                }
            }
            case '~', '!', '.', '"' -> s.lines.add(new Line(k, rest, "", ""));
            default -> SlowBurn.LOG.error("In {} nobody knows what this is: {}", s.id, l);
        }
    }

    private Script() {
    }
}
