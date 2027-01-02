package com.slowburn.love;

import com.slowburn.Conf;
import com.slowburn.Reg;
import com.slowburn.net.Net;
import com.slowburn.person.Mood;
import com.slowburn.person.Person;
import com.slowburn.person.Wear;
import com.slowburn.person.Who;
import com.slowburn.world.Town;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** A conversation that's going on: whose, where in it they are, and what was offered as an answer. */
public final class Talk {
    private static final Map<UUID, Talk> ALL = new HashMap<>();
    static final int GREY = 0xA9A3AE, FEEL = 0xE8A9BE, YOU = 0xFFF1D6, PICK = 0xFFD28A;

    /** Something you could answer: what happens, what happens when you've said it in your own words (and when they've answered that as well), and what comes after. */
    private record Choice(String text, Runnable then, Runnable told, Runnable quiet, String leads) {
        Choice(String text, Runnable then) {
            this(text, then, then, then, "");
        }
    }

    /** Whoever likes to say things in their own words, even with nobody but the town to understand them. */
    private static final Set<UUID> TYPES = new HashSet<>();

    final ServerPlayer you;
    final Person them;
    final Who who;
    final Bond bond;
    private Script.Scene scene;
    private int line, wait;
    private final List<Choice> open = new ArrayList<>();
    private Runnable after;
    private final java.util.ArrayDeque<String> todo = new java.util.ArrayDeque<>();
    // holding still, a breath away from each other
    private int near = -1, beats;
    /** Whether there's only a breath left between you, and which day that last happened by itself. */
    private boolean nigh;
    private String nearDone;
    private boolean leaning;
    // the steps of a dance: which one is asked for, how long is left, how many were right
    private int step = -1, left, steps, right;
    private String tune = "";
    private boolean ended;
    private Vec3 from;
    /** What's been said since they started talking, for whoever has to answer it. */
    final List<String> heard = new ArrayList<>();
    // an answer that's being thought about: its number, how long it's been, and what the player said
    private int asking = -1, asked;
    private String about = "";
    private Runnable next;
    /** Where they were in something that mustn't be left half done, while they answer what you've typed. */
    private Kept kept;

    private record Kept(Script.Scene scene, int line, Runnable after, List<Choice> open) {
    }

    /** It's the player's turn to say something, for how long it has been, and how often what they said led nowhere. */
    private boolean turn;
    private int idle, astray, auto;
    /** What could be done, for somebody who'd like to be reminded. */
    private final List<Choice> ideas = new ArrayList<>();
    final Wits.Thread wits = new Wits.Thread();
    /** What they typed last, and how long it's been since something happened between you that nobody had asked for. */
    private String typed = "";
    private int calm;

    /** Whatever they type is what they say: always with an AI, and without one as soon as they've started to. */
    private boolean free() {
        return Mind.on(this.you) || TYPES.contains(this.you.getUUID());
    }

    private Talk(ServerPlayer you, Person them) {
        this.you = you;
        this.them = them;
        this.who = them.who();
        this.bond = Hearts.of(you).with(this.who);
        this.from = you.position();
        show();
    }

    /** Nobody's really there: only to see what an AI would be told. */
    Talk(ServerPlayer you, Who who, Bond bond) {
        this.you = you;
        this.them = null;
        this.who = who;
        this.bond = bond;
    }

    public static Talk of(ServerPlayer p) {
        return ALL.get(p.getUUID());
    }

    public static boolean busy(Person w) {
        for (Talk t : ALL.values()) {
            if (t.them == w) {
                return true;
            }
        }
        return false;
    }

    static int day(ServerPlayer p) {
        return (int) (p.serverLevel().getDayTime() / 24000);
    }

    // ------------------------------------------------------------------ beginning

    /** Somebody walked up to somebody. */
    public static void begin(ServerPlayer p, Person w) {
        if (of(p) != null) {
            if (of(p).turn) {
                of(p).yourTurn();
            } else {
                hurry(p);
            }
            return;
        }
        if (busy(w) || Duo.busy(w)) {
            say(p, Component.literal("* " + w.who().first() + " is talking to somebody else.").withStyle(style(GREY, true)));
            return;
        }
        Bond b = Hearts.of(p).with(w.who());
        int today = day(p);
        boolean fresh = b.talkDay != today, never = b.talkDay < 0;
        int away = never ? 0 : today - b.talkDay;
        Talk t = open(p, w);
        if (never) {
            b.fact(today, "you met for the first time");
        }
        Script.Scene s = never ? Script.get(t.who, "meet") : null;
        if (t.missed(away)) {
            // whatever else there is can wait for that
            t.reunion();
            return;
        }
        if (s == null && !Hearts.of(p).young) {
            s = t.find("must");
        }
        String storm = s == null && !Hearts.of(p).young ? b.mem.remove("storm") : null;
        if (storm != null && !Mind.on(p)) {
            String own = Script.own(t.who, "storm.greet");
            if (own != null) {
                // the first time you see each other after that
                String[] any = own.split("\\|\\|");
                t.them.feel(Mood.FLUSTERED);
                t.lines(any[p.getRandom().nextInt(any.length)]);
                t.next = t::menu;
                return;
            }
        }
        if (s == null && t.steals(22)) {
            t.steal();
            return;
        }
        if (s == null && Mind.on(p)) {
            t.think("(The player walks up to you" + (fresh ? ", for the first time today" : " again") + (storm != null ? ", and it's the first time since that kiss that got out of hand: you can't quite look at them normally, and you can't stop smiling" : "") + ". Say hello in a way that fits how things stand and what has happened between you.)");
            return;
        }
        if (s == null) {
            s = t.find(fresh ? "greet" : "again");
        }
        if (s != null) {
            t.after = t::menu;
            t.go(s);
        } else {
            t.menu();
        }
    }

    private static Talk open(ServerPlayer p, Person w) {
        Talk t = new Talk(p, w);
        ALL.put(p.getUUID(), t);
        Net.to(p, "talking");
        w.hear(p);
        Bond b = t.bond;
        int today = day(p);
        if (b.talkDay != today) {
            // what was a fire yesterday is warm today
            if (b.talkDay >= 0) {
                b.heat(-Math.min(b.heat, (b.together() ? 3 : 6) * (today - b.talkDay)));
            }
            b.talks = 0;
        }
        b.talkDay = today;
        return t;
    }

    /** This time it's them who walked up to you: with something on their mind, or somewhere to go. */
    public static void comes(ServerPlayer p, Person w) {
        if (of(p) != null || busy(w) || Duo.busy(p) || Duo.busy(w)) {
            return;
        }
        Bond b = Hearts.of(p).with(w.who());
        if (b.talkDay < 0) {
            begin(p, w);
            return;
        }
        int away = day(p) - b.talkDay;
        Talk t = open(p, w);
        if (t.missed(away)) {
            t.reunion();
            return;
        }
        if (t.steals(36)) {
            t.steal();
            return;
        }
        boolean young = Hearts.of(p).young;
        List<Script.Scene> where = t.dates();
        if (!young && (b.love >= 45 || b.heat >= 25) && b.state != Bond.State.EX && b.dateDay != day(p) && !where.isEmpty() && p.getRandom().nextInt(100) < 55) {
            // somewhere you haven't been for longest, as a rule
            where = t.few(where, 3);
            t.plan = where.get(p.getRandom().nextInt(where.size()));
            String plan = Script.own(t.who, "plan." + t.plan.id.substring(5));
            b.mem.put("plan", plan == null ? "an evening out" : plan);
        }
        if (Mind.on(p)) {
            t.coming = true;
            t.think("(You've seen the player, and walked up to them by yourself. They haven't said anything yet. " + (t.plan == null ? "Say why you've come: something that's on your mind, something you'd like to know about them, or only that you wanted to see them." : "You've come to ask them out. What you have in mind is " + b.mem.get("plan") + ". Ask them, in your own way, and wait for their answer.") + " Use nothing for do.)");
            return;
        }
        t.fallback();
    }

    /** Where they'd like to take you, if that's what they've come for. */
    private Script.Scene plan;
    private boolean coming;

    /** What they say when they've come by themselves, as it's written down. */
    private void fallback() {
        this.after = this::menu;
        Script.Scene s = find(this.plan != null ? "invite" : "visit");
        if (s == null || Hearts.of(this.you).young) {
            s = Script.get(this.who, "visit.hello");
        }
        go(s);
    }

    /** You've said yes: then they take you there. */
    private void invited() {
        Script.Scene s = this.plan;
        this.plan = null;
        if (s == null) {
            menu();
            return;
        }
        leave(s);
        if (!s.lines.isEmpty() && s.lines.get(0).text().equals("@yes")) {
            this.line = 1;
        }
    }

    /** No more of them than this, and those that there haven't been for longest. */
    private List<Script.Scene> few(List<Script.Scene> all, int most) {
        if (all.size() <= most) {
            return all;
        }
        List<Script.Scene> l = new ArrayList<>(all);
        java.util.Collections.shuffle(l, new java.util.Random(day(this.you) * 31L + this.who.ordinal()));
        l.sort(java.util.Comparator.comparingInt(s -> this.bond.said.getOrDefault(s.id, -1)));
        l = l.subList(0, most);
        List<Script.Scene> out = new ArrayList<>();
        for (Script.Scene s : all) {
            if (l.contains(s)) {
                out.add(s);
            }
        }
        return out;
    }

    /** Straight into one scene, and then it's over. */
    public static Talk run(ServerPlayer p, Person w, String id) {
        Script.Scene s = Script.get(w.who(), id);
        Talk old = of(p);
        if (old != null) {
            old.finish();
        }
        Talk t = new Talk(p, w);
        Net.to(p, "talking");
        ALL.put(p.getUUID(), t);
        w.hear(p);
        t.after = t::finish;
        if (s == null) {
            t.finish();
        } else {
            t.go(s);
        }
        return t;
    }

    /** The one of these that fits best: what matters first, then something that hasn't been said for longest. */
    private Script.Scene find(String pool) {
        return find(pool, pool);
    }

    private Script.Scene find(String pool, String begins) {
        List<Script.Scene> good = new ArrayList<>();
        int most = Integer.MIN_VALUE, today = day(this.you);
        for (Script.Scene s : Script.all()) {
            if (s.who != null && s.who != this.who || !s.pool().equals(pool) || !s.id.startsWith(begins) || !fits(s, today)) {
                continue;
            }
            int first = s.number("first", 0) * 100 + (s.who == null ? 0 : 40) + Math.min(30, today - this.bond.said.getOrDefault(s.id, today - 30));
            if (first > most) {
                most = first;
                good.clear();
            }
            if (first == most) {
                good.add(s);
            }
        }
        return good.isEmpty() ? null : good.get(this.you.getRandom().nextInt(good.size()));
    }

    /** What was said longest ago, or least often, when there's nothing new: nobody ever runs out of things to say. */
    private Script.Scene again(String pool) {
        List<Script.Scene> good = new ArrayList<>();
        int least = Integer.MAX_VALUE;
        for (Script.Scene s : Script.all()) {
            if (s.who != null && s.who != this.who || !s.pool().equals(pool) || s.is("once")) {
                continue;
            }
            boolean fits = true;
            for (String w : s.when) {
                fits &= w.startsWith("cool=") || w.startsWith("first=") || is(w);
            }
            if (!fits) {
                continue;
            }
            int n = this.often.getOrDefault(s.id, 0);
            if (n < least) {
                least = n;
                good.clear();
            }
            if (n == least) {
                good.add(s);
            }
        }
        return good.isEmpty() ? null : good.get(this.you.getRandom().nextInt(good.size()));
    }

    /** How many times each scene has come up since they started talking. */
    private final Map<String, Integer> often = new HashMap<>();

    private boolean fits(Script.Scene s, int today) {
        Integer last = this.bond.said.get(s.id);
        if (last != null && (s.is("once") || today - last < s.number("cool", 0) || s.number("cool", 0) == 0 && last == today && !s.is("often"))) {
            return false;
        }
        for (String w : s.when) {
            if (!is(w)) {
                return false;
            }
        }
        return true;
    }

    /** Whether something is so. */
    boolean is(String w) {
        if (w.startsWith("!")) {
            return !is(w.substring(1));
        }
        int ge = w.indexOf(">="), lt = w.indexOf('<');
        if (ge > 0) {
            return number(w.substring(0, ge)) >= Integer.parseInt(w.substring(ge + 2));
        }
        if (lt > 0) {
            return number(w.substring(0, lt)) < Integer.parseInt(w.substring(lt + 1));
        }
        ServerLevel level = this.you.serverLevel();
        long t = level.getDayTime() % 24000;
        if (w.startsWith("state=")) {
            for (String s : w.substring(6).split(",")) {
                if (this.bond.state.name().equalsIgnoreCase(s)) {
                    return true;
                }
            }
            return false;
        }
        if (w.startsWith("flag:")) {
            return this.bond.flags.contains(w.substring(5));
        }
        if (w.startsWith("mem:")) {
            return this.bond.mem.containsKey(w.substring(4));
        }
        if (w.startsWith("at=")) {
            return Town.of(level).near(this.you.position(), w.substring(3), 14);
        }
        return switch (w) {
            case "morning" -> t < 5000 || t > 23000;
            case "day" -> t < 12000 || t > 23000;
            case "evening" -> t >= 11000 && t < 15500;
            case "night" -> t >= 12500 && t < 23000;
            case "late" -> t >= 15500 && t < 23000;
            case "rain" -> level.isRaining();
            case "dry" -> !level.isRaining();
            case "dressed" -> Hearts.of(this.you).wear != null;
            case "away" -> !Town.of(level).near(this.you.position(), "square", 70) && !Town.of(level).covers(this.you.getX(), this.you.getZ());
            case "home" -> Town.of(level).near(this.you.position(), "cottage", 14) || nearBed();
            case "others" -> others();
            case "city" -> Town.of(level).city;
            case "wall" -> wall();
            default -> true;
        };
    }

    private boolean nearBed() {
        return this.you.getRespawnPosition() != null && this.you.getRespawnPosition().distSqr(this.you.blockPosition()) < 200;
    }

    /** With somebody else at the same time. */
    private boolean others() {
        for (Who w : Who.values()) {
            if (w != this.who && Hearts.of(this.you).with(w).together()) {
                return true;
            }
        }
        return false;
    }

    private int number(String k) {
        return switch (k) {
            case "love" -> this.bond.love;
            case "heat" -> this.bond.heat;
            case "trust" -> this.bond.trust;
            case "kisses" -> this.bond.kisses;
            case "hurt" -> this.bond.hurt;
            case "talks" -> this.bond.talks;
            case "days" -> this.bond.since < 0 ? 0 : day(this.you) - this.bond.since;
            default -> 0;
        };
    }

    void go(Script.Scene s) {
        this.scene = s;
        this.line = 0;
        this.wait = 6;
        this.bond.said.put(s.id, day(this.you));
        this.often.merge(s.id, 1, Integer::sum);
    }

    /** Go on from a place in the scene, if it has one of that name. */
    private boolean jump(String label) {
        Integer i = this.scene == null ? null : this.scene.labels.get(label);
        if (i == null) {
            return false;
        }
        this.line = i;
        return true;
    }

    // ------------------------------------------------------------------ every tick

    public static void tick() {
        for (Talk t : new ArrayList<>(ALL.values())) {
            try {
                t.step();
            } catch (RuntimeException e) {
                com.slowburn.SlowBurn.LOG.error("A conversation with {} went wrong and was ended", t.who, e);
                t.finish();
            }
        }
    }

    public static void clear() {
        TYPES.clear();
        Wits.clear();
        ALL.clear();
    }

    private void step() {
        if (this.you.isRemoved() || !this.you.isAlive() || this.them.isRemoved() || !this.them.isAlive() || this.you.level() != this.them.level()) {
            finish();
            return;
        }
        show();
        boolean together = Duo.of(this.you) != null;
        if (!together && this.you.distanceToSqr(this.them) > 90) {
            if (this.scene != null || !this.open.isEmpty()) {
                act("You walk away in the middle of it.");
            }
            finish();
            return;
        }
        if (this.asking >= 0 && ++this.asked > 440) {
            answered(this.you, this.asking, null);
            return;
        }
        if (this.turn) {
            this.idle++;
        }
        tellOn();
        // when it's like that between you, you can hear it in your own ears, even while you're only talking
        if (this.near < 0 && this.bond.heat >= 55 && !Hearts.of(this.you).young && this.bond.hurt < 40 && this.you.distanceToSqr(this.them) < 12 && this.you.tickCount % Math.max(17, 42 - this.bond.heat / 4) == 0) {
            this.you.playNotifySound(Reg.HEART.get(), SoundSource.PLAYERS, 0.10f + (this.bond.heat - 55) * 0.004f, 1);
            Net.to(this.you, "beat");
        }
        if (this.near >= 0) {
            hold();
            return;
        }
        if (this.step >= 0) {
            dance();
            return;
        }
        if (this.wait > 0) {
            this.wait--;
            return;
        }
        if (!this.todo.isEmpty()) {
            doing();
            return;
        }
        if (this.next != null) {
            Runnable n = this.next;
            this.next = null;
            n.run();
            return;
        }
        if (!this.open.isEmpty() || this.scene == null) {
            return;
        }
        if (this.line >= this.scene.lines.size()) {
            over();
            return;
        }
        Script.Line l = this.scene.lines.get(this.line++);
        switch (l.kind()) {
            case ':' -> speak(l.text());
            case '*' -> act(l.text());
            case '~' -> feel(l.text());
            case '"' -> yours(l.text());
            case '!' -> does(l.text());
            case '>' -> {
                if (!jump(l.to())) {
                    over();
                }
            }
            case '.' -> over();
            case '?' -> {
                this.line--;
                offer();
            }
            default -> {
            }
        }
    }

    /** All the answers that stand together here. */
    private void offer() {
        List<Choice> all = new ArrayList<>();
        while (this.line < this.scene.lines.size() && this.scene.lines.get(this.line).kind() == '?') {
            Script.Line l = this.scene.lines.get(this.line++);
            String text = l.text();
            // an answer can have a condition of its own: ? [love>=300] "..."
            if (text.startsWith("[")) {
                int e = text.indexOf(']');
                if (!is(text.substring(1, e))) {
                    continue;
                }
                text = text.substring(e + 1).trim();
            }
            String said = text;
            all.add(new Choice(text, () -> chosen(l, said, false, true), () -> chosen(l, said, true, true), () -> chosen(l, said, true, false), leads(l)));
        }
        if (this.auto > 0 && !all.isEmpty()) {
            // they've said it already, or there wouldn't be a scene
            this.auto--;
            all.get(0).quiet().run();
            return;
        }
        if (free() && all.size() == 1) {
            all.get(0).then().run();
            return;
        }
        ask(all);
    }

    /** You've chosen it: whether you've said it already, and whether they've still got to say something to that. */
    private void chosen(Script.Line l, String said, boolean quiet, boolean replies) {
        if (!quiet) {
            yours(said);
            this.wait = 16;
        }
        if (!l.does().isEmpty()) {
            does(l.does());
            if (this.scene != null && this.scene.pool().equals("flirt") && !l.does().contains("mood:")) {
                this.them.feel(this.bond.heat >= 40 ? Mood.FLUSTERED : Mood.SHY);
            }
        }
        if (!l.reply().isEmpty() && replies) {
            // what they say to that, and not to anything else
            for (String part : l.reply().split("//")) {
                part = part.trim();
                if (part.startsWith("*")) {
                    this.todo.add("*" + part.substring(1).trim());
                } else if (!part.isEmpty()) {
                    this.todo.add(":" + part);
                }
            }
        }
        if (!l.to().isEmpty() && !jump(l.to())) {
            this.line = this.scene == null ? 0 : this.scene.lines.size();
        }
    }

    /** How it goes on from an answer, in a few words, for somebody who has to lead up to it. */
    private String leads(Script.Line l) {
        Integer at = l.to().isEmpty() ? null : this.scene.labels.get(l.to());
        int i = at == null ? this.line : at;
        while (at == null && i < this.scene.lines.size() && this.scene.lines.get(i).kind() == '?') {
            i++;
        }
        StringBuilder b = new StringBuilder();
        for (int n = 0; i < this.scene.lines.size() && n < 3 && b.length() < 150; i++) {
            Script.Line o = this.scene.lines.get(i);
            if ("?.>".indexOf(o.kind()) >= 0) {
                break;
            }
            if (":*~".indexOf(o.kind()) < 0) {
                continue;
            }
            String t = o.text().startsWith("@") ? Script.own(this.who, o.text().substring(1)) : o.text();
            if (t != null) {
                b.append(b.length() > 0 ? " " : "").append(fill(t).replace("//", "").replaceAll("\\s+", " ").trim());
                n++;
            }
        }
        return b.length() > 200 ? b.substring(0, 200) + "..." : b.toString();
    }

    private void over() {
        this.scene = null;
        Runnable r = this.after;
        this.after = null;
        if (r != null) {
            r.run();
        } else {
            menu();
        }
    }

    /** It's over, however it ended. */
    void finish() {
        if (this.ended) {
            return;
        }
        this.ended = true;
        ALL.remove(this.you.getUUID(), this);
        Duo d = Duo.of(this.you);
        if (d != null) {
            d.end();
        }
        tune("off");
        Net.to(this.you, "end");
        this.them.heard();
        this.them.dressedUp = false;
        if (this.them.wear() != this.who.day) {
            this.them.wear(this.who.day);
        }
    }

    public static void leave(ServerPlayer p) {
        Talk t = of(p);
        if (t != null) {
            t.finish();
        } else if (Duo.of(p) != null) {
            Duo.of(p).end();
        }
    }

    /** There's no AI any more, in the middle of it: then there has to be something to pick after all. */
    static void alone(ServerPlayer p) {
        Talk t = of(p);
        if (t != null && t.turn) {
            if (t.free()) {
                t.yourTurn();
                return;
            }
            t.turn = false;
            if (t.open.isEmpty()) {
                t.menu();
            } else {
                t.ask(new ArrayList<>(t.open));
            }
        }
    }

    /** Let go: only half a step back, if you were about to be kissed. */
    public static void away(ServerPlayer p) {
        Talk t = of(p);
        if (t != null && t.near >= 0 && !t.open.isEmpty()) {
            t.parted(t.nigh ? "tease" : "back");
        } else {
            leave(p);
        }
    }

    /** Whether there's nothing going on just now that a step or two would spoil. */
    public static boolean easy(ServerPlayer p) {
        Talk t = of(p);
        return t != null && t.scene == null && t.near < 0 && t.step < 0 && t.todo.isEmpty() && t.telling.isEmpty();
    }

    /** Whether it's up to the player to say or pick something. */
    public static boolean waits(ServerPlayer p) {
        Talk t = of(p);
        return t != null && t.near < 0 && t.step < 0 && (t.turn || !t.open.isEmpty());
    }

    /** Whoever they're talking to. */
    public static Person with(ServerPlayer p) {
        Talk t = of(p);
        return t == null ? null : t.them;
    }

    /** They want to use their own feet again. */
    public static void loose(ServerPlayer p) {
        Talk t = of(p);
        Duo d = Duo.of(p);
        if (d != null && (t == null || waits(p))) {
            d.end();
        }
    }

    /** Read faster. */
    public static void hurry(ServerPlayer p) {
        Talk t = of(p);
        if (t != null && t.yours) {
            // when you've had enough, or enough for now
            t.yours = false;
            t.wait = Math.min(t.wait, 6);
        } else if (t != null && t.turn && !t.open.isEmpty()) {
            if (t.idle > 25) {
                t.silence();
            }
        } else if (t != null && t.near < 0 && Duo.of(p) == null) {
            t.wait = Math.min(t.wait, 2);
        }
    }

    // ------------------------------------------------------------------ what's written

    static Style style(int colour, boolean italic) {
        return Style.EMPTY.withColor(colour).withItalic(italic);
    }

    static void say(ServerPlayer p, Component c) {
        if (c.getString().contains("{clock}")) {
            // what time it is where they are is for their own computer to say
            CompoundTag t = new CompoundTag();
            t.putString("line", Component.Serializer.toJson(c));
            Net.to(p, "clock", t);
            return;
        }
        p.sendSystemMessage(c);
    }

    /** What a clock says that nobody here can see, for anything that has to have some words there. */
    private static String unseen(String s) {
        return s.replace("{clock}", "very late, by your clock");
    }

    String fill(String s) {
        if (s.indexOf('{') < 0) {
            return s;
        }
        s = s.replace("{you}", this.you.getGameProfile().getName()).replace("{who}", this.who.first()).replace("{full}", this.who.full);
        s = s.replace("{they}", this.who.they()).replace("{them}", this.who.them()).replace("{their}", this.who.their());
        s = s.replace("{They}", cap(this.who.they())).replace("{Their}", cap(this.who.their())).replace("{Them}", cap(this.who.them())).replace("{day}", this.you.serverLevel().getDayTime() % 24000 > 12500 ? "tonight" : "today");
        s = s.replace("{crier}", this.who == Who.DEV ? "Mira" : "Dev").replace("{singer}", this.who == Who.JUNO ? "Theo" : "Juno");
        s = s.replace("{theirs}", this.who.her ? "hers" : "his").replace("{themself}", this.who.her ? "herself" : "himself");
        s = s.replace("{s}", "s").replace("{es}", "es").replace("{is}", "is").replace("{has}", "has").replace("{was}", "was");
        if (s.contains("{Scent}")) {
            s = s.replace("{Scent}", cap(Script.own(this.who, "scent")));
        }
        if (s.contains("{scent}")) {
            String of = Script.own(this.who, "scent");
            s = s.replace("{scent}", of == null ? "the sea" : of);
        }
        for (Map.Entry<String, String> e : this.bond.mem.entrySet()) {
            s = s.replace("{" + e.getKey() + "}", e.getValue());
        }
        return s;
    }

    private static String cap(String s) {
        return s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
    }

    private int reading(String s) {
        return (int) (Mth.clamp(16 + s.length() * 0.62f, 22, 95) / Conf.TALK.get());
    }

    void speak(String s) {
        if (s.startsWith("@")) {
            String own = Script.own(this.who, s.substring(1));
            if (own == null) {
                return;
            }
            // one line can have several sayings in it, with their own little actions
            for (String part : own.split("//")) {
                part = part.trim();
                if (part.startsWith("*")) {
                    act(part.substring(1).trim());
                } else if (!part.isEmpty()) {
                    speak(part);
                }
            }
            return;
        }
        s = fill(s);
        say(this.you, Component.literal(this.who.first()).withStyle(style(this.who.colour, false).withBold(true)).append(Component.literal("  " + s).withStyle(style(0xFFFFFF, false).withBold(false))));
        hear(this.who.first() + ": " + unseen(s));
        this.them.speak(unseen(s));
        this.wait = Math.max(this.wait, 0) + reading(s);
    }

    void act(String s) {
        s = fill(s);
        // if it says that they shrug, they do
        if (Duo.of(this.you) == null && this.them.act().isEmpty() && s.matches("^(He|She|His|Her|" + java.util.regex.Pattern.quote(this.who.first()) + ")\\b.*")) {
            Deeds.Deed d = Deeds.of(s, Deeds.alone());
            if (d != null) {
                this.them.act(d.clip(), d.ticks());
            }
        }
        hear("(" + s + ")");
        say(this.you, Component.literal("* " + s).withStyle(style(GREY, true)));
        this.wait = Math.max(this.wait, 0) + (int) (reading(s) * 0.8f);
    }

    void feel(String s) {
        s = fill(s);
        say(this.you, Component.literal("~ " + s).withStyle(style(FEEL, true)));
        this.wait = Math.max(this.wait, 0) + (int) (reading(s) * 0.85f);
    }

    private void hear(String s) {
        this.heard.add(s);
        while (this.heard.size() > 18) {
            this.heard.remove(0);
        }
    }

    void yours(String s) {
        hear(s.startsWith("\"") ? "Player: " + fill(s) : "(The player does this: " + fill(s) + ")");
        if (!s.startsWith("\"")) {
            // something you do, and not something you say
            say(this.you, Component.literal("> " + fill(s)).withStyle(style(PICK, true)));
            this.wait = Math.max(this.wait, 14);
            return;
        }
        say(this.you, Component.literal("You").withStyle(style(PICK, false).withBold(true)).append(Component.literal("  " + fill(s)).withStyle(style(YOU, false).withBold(false))));
        this.wait = Math.max(this.wait, 14);
    }

    /** Write down some answers to choose from. They can be clicked, or picked with the number keys. */
    private void ask(List<Choice> all) {
        this.open.clear();
        this.open.addAll(all);
        if (all.isEmpty()) {
            return;
        }
        if (free()) {
            if (this.near < 0) {
                yourTurn();
            }
            return;
        }
        for (int i = 0; i < all.size(); i++) {
            MutableComponent c = Component.literal("  [" + (i + 1) + "] ").withStyle(style(this.who.colour, false).withBold(true)).append(Component.literal(fill(all.get(i).text)).withStyle(style(PICK, false).withBold(false)));
            int n = i + 1;
            say(this.you, c.withStyle(s -> s.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/slowburn say " + n)).withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("slowburn.pick", n)))));
        }
        CompoundTag t = ways(all);
        t.putInt("n", all.size());
        Net.to(this.you, "ask", t);
    }

    /** Who's waiting, for what, and what could be said or done: for the line that they type on. */
    private CompoundTag ways(List<Choice> all) {
        CompoundTag t = new CompoundTag();
        t.putBoolean("pass", !this.open.isEmpty());
        t.putBoolean("show", !Mind.on(this.you) || this.scene == null && !this.open.isEmpty());
        t.putString("who", this.who.first());
        t.putInt("colour", this.who.colour);
        String last = "";
        for (String h : this.heard) {
            last = h.startsWith(this.who.first() + ": ") ? h.substring(this.who.first().length() + 2) : last;
        }
        t.putString("last", last);
        net.minecraft.nbt.ListTag l = new net.minecraft.nbt.ListTag();
        all.forEach(c -> l.add(net.minecraft.nbt.StringTag.valueOf(fill(c.text()))));
        t.put("ideas", l);
        return t;
    }

    /** An answer has been chosen: 1 is the first. */
    public static void pick(ServerPlayer p, int n) {
        // somebody who picks would like to have something to pick from
        TYPES.remove(p.getUUID());
        idea(p, n);
    }

    /** The same, from the line that they type on. */
    public static void idea(ServerPlayer p, int n) {
        Talk t = of(p);
        if (t == null) {
            Two.pick(p, n);
            return;
        }
        List<Choice> from = t.open.isEmpty() && t.turn ? t.ideas : t.open;
        if (n < 1 || n > from.size()) {
            return;
        }
        Choice c = from.get(n - 1);
        t.open.clear();
        t.ideas.clear();
        t.turn = t.whither = false;
        t.typed = "";
        Net.to(p, "asked");
        c.then.run();
    }

    // ------------------------------------------------------------------ what happens

    /** Things that happen, one after another, as they're written in the scenes. */
    void does(String all) {
        for (String w : all.split("\\s+")) {
            if (!w.isEmpty()) {
                this.todo.add(w);
            }
        }
        doing();
        show();
    }

    private int shownLove = -1, shownHeat = -1;

    /** How things stand, in small hearts at the top of the screen, whenever it's changed. */
    private void show() {
        Bond b = this.bond;
        if (b.love == this.shownLove && b.heat == this.shownHeat) {
            return;
        }
        boolean first = this.shownLove < 0;
        if (b.heat != this.shownHeat) {
            CompoundTag n = new CompoundTag();
            n.putInt("n", b.heat);
            Net.to(this.you, "heat", n);
        }
        this.shownLove = b.love;
        this.shownHeat = b.heat;
        if (first) {
            return;
        }
        int full = 0;
        for (int at : HEARTS) {
            full += b.love >= at ? 1 : 0;
        }
        String how = b.heat >= 75 ? "{their} heart is racing" : b.heat >= 55 ? "{they} can't look away" : b.heat >= 35 ? "{they}'s blushing" : b.heat >= 15 ? "{they}'s smiling at you" : "";
        CompoundTag t = new CompoundTag();
        t.putString("who", this.who.first());
        t.putInt("colour", this.who.colour);
        t.putInt("full", full);
        t.putString("how", fill(how));
        Net.to(this.you, "bond", t);
    }

    /** How much love each of the hearts stands for. */
    public static final int[] HEARTS = { 60, 180, 320, 480, 700 };

    /** What's still to happen, up to the next thing that takes a while. */
    private void doing() {
        while (!this.todo.isEmpty()) {
            String w = this.todo.poll();
            if (w.charAt(0) == ':' || w.charAt(0) == '*') {
                if (w.charAt(0) == ':') {
                    speak(w.substring(1));
                } else {
                    act(w.substring(1));
                }
                return;
            }
            int i = Math.max(w.indexOf('+'), w.indexOf('-'));
            if (i > 0 && w.indexOf(':') < 0) {
                int by = Integer.parseInt(w.substring(i + 1)) * (w.charAt(i) == '-' ? -1 : 1);
                // flirting goes straight to people's heads
                boolean flirt = by > 0 && this.scene != null && this.scene.pool().equals("flirt");
                switch (w.substring(0, i)) {
                    case "love" -> love(flirt ? by * 5 / 2 : by);
                    case "heat" -> this.bond.heat(flirt ? by * 3 / 2 : by);
                    case "trust" -> this.bond.trust = Mth.clamp(this.bond.trust + by, -100, 100);
                    case "hurt" -> this.bond.hurt = Mth.clamp(this.bond.hurt + by, 0, 100);
                    default -> com.slowburn.SlowBurn.LOG.error("There's no such feeling as {}", w);
                }
                continue;
            }
            int c = w.indexOf(':');
            String what = c < 0 ? w : w.substring(0, c);
            doThis(what, c < 0 ? "" : w.substring(c + 1));
            if (what.equals("wait") || what.equals("fade") || what.equals("kiss") || what.equals("near") || what.equals("dance")) {
                return;
            }
        }
    }

    void love(int by) {
        double k = by > 0 ? Conf.PACE.get() : 1;
        Bond.State was = this.bond.state;
        this.bond.love((int) Math.round(by * k));
        if (by >= 8) {
            hearts(3);
        }
        if (was != this.bond.state && this.bond.state == Bond.State.CRUSH) {
            Net.to(this.you, "chime");
        }
    }

    private void hearts(int n) {
        this.you.serverLevel().sendParticles(ParticleTypes.HEART, this.them.getX(), this.them.getY() + 2.0, this.them.getZ(), n, 0.3, 0.15, 0.3, 0.02);
    }

    private void doThis(String what, String v) {
        ServerLevel level = this.you.serverLevel();
        switch (what) {
            case "mood" -> this.them.feel(Mood.of(v));
            case "act" -> this.them.act(v.isEmpty() ? "" : "one." + v, 0);
            case "clip" -> {
                int s = v.indexOf('/');
                Duo.play(this.you, this.them, s < 0 ? v : v.substring(0, s), s < 0 ? 0 : Float.parseFloat(v.substring(s + 1)));
                tell(s < 0 ? v : v.substring(0, s));
                if (v.startsWith("hands") || v.startsWith("hug") || v.startsWith("dance") || v.startsWith("lean")) {
                    Gossip.seen(this.you, this.them, v);
                }
            }
            case "stop" -> {
                Duo d = Duo.of(this.you);
                if (d != null) {
                    d.end();
                }
            }
            case "wait" -> this.wait = Math.max(this.wait, 0) + Integer.parseInt(v);
            case "flag" -> this.bond.flags.add(v);
            case "unflag" -> this.bond.flags.remove(v);
            case "mem" -> {
                int e = v.indexOf('=');
                this.bond.mem.put(v.substring(0, e), v.substring(e + 1).replace('_', ' '));
            }
            case "state" -> state(Bond.State.valueOf(v.toUpperCase(Locale.ROOT)));
            case "fact" -> this.bond.fact(day(this.you), fill(v.replace('_', ' ')));
            case "last" -> this.bond.mem.put("last", v.replace('_', ' '));
            case "wrong" -> this.bond.mem.put("wrong", fill(v.replace('_', ' ')));
            case "tune" -> tune(v);
            case "fade" -> fade(v);
            case "go" -> move(v);
            case "wear" -> {
                this.them.dressedUp = !v.equals("day");
                this.them.wear(v.equals("evening") ? this.who.evening : v.equals("day") ? this.who.day : Wear.valueOf(v.toUpperCase(Locale.ROOT)));
            }
            case "give" -> {
                ItemStack s = Two.item(v);
                if (!this.you.getInventory().add(s)) {
                    this.you.drop(s, false);
                }
            }
            case "take" -> this.you.getMainHandItem().shrink(1);
            case "hearts" -> hearts(7);
            case "chime" -> Net.to(this.you, "chime");
            case "sparks" -> fireworks(level);
            case "petals" -> level.sendParticles(ParticleTypes.CHERRY_LEAVES, this.you.getX(), this.you.getY() + 4, this.you.getZ(), 80, 4, 1.5, 4, 0.02);
            case "date" -> this.bond.dateDay = day(this.you);
            case "kiss" -> kissed(v);
            case "nearly" -> {
                this.nearDone = "";
                this.again = v.equals("again");
                if (this.again) {
                    this.bond.flags.remove("almost");
                }
                nigh();
            }
            case "after" -> afterwards();
            case "near" -> {
                // a breath away. it goes on to "kissed", "turned" or "broke"
                this.near = 0;
                this.beats = 0;
                this.leaning = false;
                this.nearDone = v;
                Duo.play(this.you, this.them, v.equals("sit") ? "gaze" : "close", 0);
                CompoundTag t = new CompoundTag();
                t.putInt("heat", this.bond.heat);
                Net.to(this.you, "near", t);
                tell("close");
                List<Choice> l = new ArrayList<>();
                l.add(new Choice("Kiss {them}. (wait until {they} look{s} at your mouth)".replace("{s}", "s"), this::lean));
                l.add(new Choice("Don't move. Hold {their} gaze.", this::gaze));
                l.add(new Choice("Step back.", () -> parted("back")));
                ask(l);
            }
            case "dance" -> {
                this.steps = Integer.parseInt(v);
                this.right = 0;
                this.step = 0;
                this.left = 0;
                Duo.play(this.you, this.them, "dance", 1.1f);
            }
            case "guests" -> Town.of(level).guests(level, this.them, v.equals("off"));
            case "follow" -> this.them.follow(this.you);
            case "stay" -> this.them.follow(null);
            case "letter" -> Letters.give(this.you, this.who, v);
            case "late" -> {
                // the hours go by, if nobody else would mind
                if (this.you.server.getPlayerCount() < 2) {
                    long d = level.getDayTime(), to = Long.parseLong(v);
                    level.setDayTime(d - d % 24000 + (d % 24000 > to ? 24000 : 0) + to);
                }
            }
            case "sorry" -> this.bond.hurt = Math.max(0, this.bond.hurt - 40);
            case "forget" -> this.bond.mem.remove(v);
            case "end" -> this.after = this::finish;
            case "invited" -> this.after = this::invited;
            case "leaves" -> {
                // this time it's them
                state(Bond.State.EX);
                this.bond.facts.remove(this.bond.facts.size() - 1);
                this.bond.fact(day(this.you), "you ended it, because the player kept seeing somebody else");
                this.bond.hurt = Math.min(100, this.bond.hurt + 20);
                this.after = this::finish;
                this.them.away(this.you);
            }
            default -> com.slowburn.SlowBurn.LOG.error("In {} nobody knows how to do {}", this.scene == null ? "?" : this.scene.id, what);
        }
    }

    private void state(Bond.State s) {
        this.bond.state = s;
        this.bond.since = day(this.you);
        this.bond.fact(day(this.you), switch (s) {
            case DATING -> "you agreed to be together, only the two of you";
            case ENGAGED -> "the player went down on one knee, and you said yes";
            case MARRIED -> "you got married in the rose garden, with the whole town there";
            case EX -> "the player ended it between you";
            default -> "things changed between you";
        });
        if (s == Bond.State.EX) {
            this.bond.heat = 0;
            this.bond.love = Math.min(this.bond.love, 420);
            this.them.follow(null);
        }
        if (s == Bond.State.MARRIED) {
            Hearts.of(this.you).wed = true;
            this.them.live(this.you);
        } else if (s == Bond.State.EX) {
            this.them.live(null);
        }
    }

    private void tune(String v) {
        if (!v.equals(this.tune)) {
            this.tune = v;
            CompoundTag t = new CompoundTag();
            t.putString("name", v);
            Net.to(this.you, "tune", t);
        }
    }

    private void fade(String v) {
        CompoundTag t = new CompoundTag();
        t.putString("say", v.replace('_', ' '));
        Net.to(this.you, "fade", t);
        this.wait = Math.max(this.wait, 0) + 11;
    }

    /** Both of them go somewhere, behind a dark screen. */
    private void move(String place) {
        Town town = Town.of(this.you.serverLevel());
        Vec3 to = town.at(place, this.you);
        if (to == null) {
            return;
        }
        Duo d = Duo.of(this.you);
        if (d != null) {
            d.end();
        }
        float yaw = town.yaw(place);
        Vec3 f = Duo.ahead(yaw).scale(0.8);
        this.you.teleportTo(this.you.serverLevel(), to.x + f.x, to.y, to.z + f.z, yaw + 180, 0);
        this.them.moveTo(to.x - f.x, to.y, to.z - f.z, yaw, 0);
        this.from = to;
    }

    static void fireworks(ServerLevel level, Vec3 at) {
        RandomSource r = level.random;
        for (int i = 0; i < 3; i++) {
            ItemStack rocket = Letters.rocket(r);
            level.addFreshEntity(new net.minecraft.world.entity.projectile.FireworkRocketEntity(level, at.x + r.nextGaussian() * 9, at.y + 2, at.z + r.nextGaussian() * 9, rocket));
        }
    }

    private void fireworks(ServerLevel level) {
        fireworks(level, this.you.position());
    }

    // ------------------------------------------------------------------ a breath away

    /** How much it takes before they'll want you to. */
    private boolean would() {
        Bond b = this.bond;
        String needs = Script.own(this.who, "needs");
        if (b.hurt >= 50 || needs != null && !b.flags.contains(needs)) {
            return false;
        }
        if (b.state == Bond.State.EX) {
            return b.love >= 250 && b.heat >= 40;
        }
        return b.together() || b.kisses > 0 || b.love >= 110 && b.heat >= 25 || b.heat >= 65;
    }

    private void hold() {
        if (Duo.of(this.you) == null) {
            // something has come between them
            this.near = -1;
            finish();
            return;
        }
        this.near++;
        // the heart: faster with every breath
        int every = Math.max(9, 24 - this.near / 14 - this.bond.heat / 14 - (this.nigh ? 4 : 0));
        if (this.near % every == 0) {
            this.you.playNotifySound(Reg.HEART.get(), SoundSource.PLAYERS, Math.min(1.3f, 0.5f + this.near / 260f), 1 + this.near / 700f);
            Net.to(this.you, "beat");
        }
        if (this.nigh) {
            breath();
            return;
        }
        if (this.near % 100 == 0) {
            this.bond.heat(3);
            this.beats++;
        }
        if (this.beats >= 3 && this.near % 100 == 55) {
            if (would() && (this.bond.heat >= 60 || this.bond.together())) {
                // somebody has to
                act("{who} doesn't wait for you any longer.");
                this.wait = 0;
                begun();
            } else {
                parted("broke");
            }
        }
    }

    /** The moment has been tried. In the clip they look at your mouth from about the 20th tick to the 66th of every hundred. */
    private void lean() {
        if (this.nigh) {
            // it was only ever a breath away
            begun();
            return;
        }
        int t = this.near % 100;
        boolean good = t >= 15 && t <= 78;
        if (!would()) {
            this.leaning = true;
            parted("turned");
        } else if (!good && !this.bond.together() && this.bond.kisses < 3 && this.bond.flags.add("early")) {
            // only ever once: the next time they're ready for it
            parted("early");
        } else if (stops()) {
            act("{who} stops, just before your lips touch.");
            nigh();
        } else {
            begun();
        }
    }

    /** Now and then it's nearly a kiss first: once before the very first one, and after that not every day. */
    private boolean stops() {
        Bond b = this.bond;
        if (!this.nearDone.isEmpty() || b.flags.contains("fight") || b.hurt >= 30) {
            return false;
        }
        RandomSource r = this.you.getRandom();
        if (b.kisses == 0) {
            return r.nextInt(100) < 55 && b.flags.add("nigh");
        }
        String today = "" + day(this.you);
        if (today.equals(b.mem.get("nighday")) || r.nextInt(100) >= 18) {
            return false;
        }
        b.mem.put("nighday", today);
        return true;
    }

    /** So near that it would only take a breath. Whoever can't bear it any longer has lost. */
    private void nigh() {
        this.near = 0;
        this.beats = 0;
        this.leaning = false;
        this.lingered = false;
        this.nigh = true;
        Duo.play(this.you, this.them, "almost", 0);
        CompoundTag t = new CompoundTag();
        t.putInt("heat", Math.max(60, this.bond.heat));
        t.putBoolean("nigh", true);
        Net.to(this.you, "near", t);
        tell("almost");
        List<Choice> l = new ArrayList<>();
        l.add(new Choice("Kiss {them}.", this::lean));
        l.add(new Choice("Stay there. Make {them} wait.", this::linger));
        l.add(new Choice("Pull away, smiling.", () -> parted("tease")));
        ask(l);
    }

    private boolean lingered;

    private void linger() {
        this.bond.heat(8);
        this.lingered = true;
        List<Choice> l = new ArrayList<>();
        l.add(new Choice("Kiss {them}.", this::lean));
        l.add(new Choice("Pull away, smiling.", () -> parted("tease")));
        ask(l);
    }

    /** What happens if nobody moves. */
    private void breath() {
        int most = Math.max(300, 620 - this.bond.heat * 3);
        if (this.near % 100 == 0) {
            this.bond.heat(4);
        }
        if (this.near == 190 && !this.again && !("" + day(this.you)).equals(this.bond.mem.get("brokeday")) && this.you.getRandom().nextInt(100) < (this.bond.kisses == 0 ? 30 : 14)) {
            this.bond.mem.put("brokeday", "" + day(this.you));
            parted("broken");
        } else if (this.near >= most) {
            act("{who} gives in first.");
            love(6);
            this.bond.fact(day(this.you), "you both stopped a breath away from a kiss to see who'd give in first, and you did");
            begun();
        }
    }

    /** Whether you've been interrupted already, and this is the second try. */
    private boolean again;
    private String last = "";

    /** What they say after that kiss. */
    private void afterwards() {
        if (this.last.equals("caught")) {
            own("caught");
            if (this.scene == null) {
                this.next = this::over;
            }
            return;
        }
        Script.Scene s = Script.get(this.who, "after." + this.last);
        if (s == null) {
            s = Script.get(this.who, "after");
        }
        if (s != null) {
            go(s);
        }
    }

    public static void kiss(ServerPlayer p) {
        Talk t = of(p);
        if (t != null && t.near >= 0 && !t.open.isEmpty()) {
            t.open.clear();
            Net.to(p, "asked");
            t.lean();
        }
    }

    private void gaze() {
        this.bond.heat(8);
        feel(GAZE[Math.min(GAZE.length - 1, this.beats)]);
        this.wait = 0;
        List<Choice> l = new ArrayList<>();
        l.add(new Choice("Kiss {them}.", this::lean));
        if (this.beats < 2) {
            l.add(new Choice("Don't move.", this::gaze));
        }
        l.add(new Choice("Step back.", () -> parted("back")));
        ask(l);
    }

    private static final String[] GAZE = { "You don't look away. Neither does {who}, and the colour climbs slowly up {their} neck.", "You can hear your own pulse. Your mouth's gone dry.", "You can feel {their} breath on your lips. Neither of you looks away." };

    /** Lips have met. */
    private void begun() {
        this.near = -1;
        this.nigh = this.again = false;
        this.open.clear();
        Net.to(this.you, "asked");
        Net.to(this.you, "met");
        String kind = kind();
        if (this.lingered && !scripted() && this.bond.heat >= 60 && slowly()) {
            // that's what comes of making somebody wait
            kind = "yours";
            this.eager = true;
        }
        this.last = kind;
        kissed(kind);
        if (!jump("kissed") && this.scene == null && kind.equals("caught")) {
            this.next = this::afterwards;
        } else if (this.scene == null) {
            Script.Scene s = Script.get(this.who, "after." + kind);
            if (s == null) {
                s = Script.get(this.who, "after");
            }
            if (s != null) {
                go(s);
                this.wait = length(kind);
            }
        }
    }

    /** Which kiss it is, from how things are. */
    private String kind() {
        Bond b = this.bond;
        ServerLevel level = this.you.serverLevel();
        if (b.flags.remove("fight")) {
            return "fight";
        }
        if (level.isRainingAt(this.you.blockPosition().above(2))) {
            return "rain";
        }
        if (this.nearDone.equals("night")) {
            return "goodnight";
        }
        if (this.nearDone.equals("dip")) {
            return "dip";
        }
        if (b.kisses == 0) {
            return "first";
        }
        if (b.love >= 300 && b.together() && since("caught") >= 3 && !scripted() && company() && this.you.getRandom().nextInt(100) < 22) {
            // you can't always have a whole square to yourselves
            return "caught";
        }
        if (b.love >= 500 && b.together() && b.heat >= 35) {
            int n = this.you.getRandom().nextInt(10);
            return b.heat >= 60 && n < 4 ? "sudden" : n < 7 ? "deep" : "slow";
        }
        return b.love >= 300 || b.heat >= 50 ? "first" : "peck";
    }

    /** Whether this is a scene that has plans of its own for what comes after a kiss. */
    private boolean scripted() {
        return this.scene != null && this.scene.labels.containsKey("kissed") && !this.scene.id.startsWith("almost") && !this.scene.id.startsWith("close");
    }

    /** How many days ago that was; a very long time, if it never was. */
    private int since(String what) {
        String d = this.bond.mem.get(what);
        try {
            return d == null ? 999 : day(this.you) - Integer.parseInt(d);
        } catch (NumberFormatException e) {
            return 999;
        }
    }

    /** Whether there's anybody about who could come round a corner. */
    private boolean company() {
        return !this.you.serverLevel().getEntitiesOfClass(Person.class, this.you.getBoundingBox().inflate(26, 8, 26), e -> e != this.them && e.isAlive()).isEmpty();
    }

    /** One of the things that they'd say at a time like that, all of it at once. */
    private void own(String key) {
        says(Script.own(this.who, key));
    }

    private void says(String own) {
        if (own == null) {
            return;
        }
        String[] any = own.split("\\|\\|");
        for (String part : any[this.you.getRandom().nextInt(any.length)].split("//")) {
            part = part.trim();
            if (part.startsWith("*")) {
                act(part.substring(1).trim());
            } else {
                speak(part);
            }
        }
    }

    static int length(String kind) {
        return switch (kind) {
            case "first" -> 250;
            case "peck" -> 150;
            case "deep" -> 560;
            case "sudden" -> 480;
            case "rain" -> 520;
            case "fight" -> 275;
            case "dip" -> 440;
            case "goodnight" -> 420;
            case "slow" -> 724;
            case "yours" -> 4800;
            case "reunion" -> 340;
            case "caught" -> 400;
            case "goodbye" -> 500;
            default -> 110;
        };
    }

    private void kissed(String kind) {
        if (kind.isEmpty()) {
            kind = kind();
        }
        this.lingered = false;
        if (this.eager && kind.equals("yours")) {
            Net.to(this.you, "eager");
        }
        this.eager = false;
        Duo d = Duo.play(this.you, this.them, "kiss." + kind, 0);
        d.age = 0;
        tell("kiss." + kind);
        this.yours = kind.equals("yours");
        if (kind.equals("caught")) {
            this.bond.mem.put("caught", "" + day(this.you));
        }
        if (!kind.equals("slow") && !kind.equals("yours")) {
            // nobody else is there, for that one
            Gossip.seen(this.you, this.them, "kiss");
        }
        boolean lips = !kind.equals("hand") && !kind.equals("forehead");
        if (lips) {
            this.bond.kisses++;
            this.bond.fact(day(this.you), this.bond.kisses == 1 ? "your first kiss together" + (kind.equals("rain") ? ", in the rain" : "") : switch (kind) {
                case "rain" -> "you kissed in the rain";
                case "fight" -> "you kissed in the middle of an argument";
                case "deep" -> "a long, breathless kiss";
                case "sudden" -> "a kiss that started in the middle of a sentence, because neither of you could wait";
                case "dip" -> "a kiss where one of you was dipped, like in a story";
                case "goodnight" -> "a goodnight kiss";
                case "reunion" -> "the player had been away for days: you ran to them, and kissed them before either of you had said a word";
                case "caught" -> "somebody walked in on you kissing; you both jumped apart and pretended that nothing was going on, and as soon as they'd gone you kissed twice as hard";
                case "goodbye" -> "you tried to say goodbye, and came back twice for another kiss, because you couldn't leave";
                case "slow" -> "a very slow kiss, that neither of you will forget";
                case "yours" -> "a long kiss that the player led: you let them, and you liked it";
                default -> "you kissed";
            });
            this.bond.flags.add("kissed");
            Net.to(this.you, "swell");
        }
        love(lips ? 14 : 8);
        // one kiss doesn't put it out. between two people who are together it hardly even helps
        this.bond.heat(kind.equals("deep") || kind.equals("slow") || kind.equals("sudden") ? this.bond.together() ? -6 : -20 : 6);
        this.wait = length(kind);
        this.them.feel(Mood.LOVE);
    }

    /** Whether it's the player who leads, where it was last that they touched or kissed them, and when. */
    private boolean yours;
    private int touched = -1, touchedAt;
    private final Set<Integer> places = new HashSet<>();
    private static final String[] PLACES = { "lips", "corner", "cheek", "nose", "forehead", "eyelid", "chin", "face", "ear", "hair", "back", "hold", "away", "tip", "almost", "return", "air", "again", "after", "letgo", "wild", "knees", "enough" };
    /** From here on it's about a kiss that's got out of hand. */
    private static final int STORM = 15;
    private boolean eager;

    /** Out of a kiss that's going on already: from here, it's theirs. */
    public static void take(ServerPlayer p) {
        Talk t = of(p);
        Duo d = Duo.of(p);
        if (t == null || d == null || t.yours || d.them != t.them || !d.clip.startsWith("kiss.") || d.clip.equals("kiss.yours") || d.clip.equals("kiss.hand") || d.clip.equals("kiss.forehead")) {
            return;
        }
        t.telling.clear();
        Duo.play(p, t.them, "kiss.yours", 0).age = 0;
        t.yours = true;
        t.wait = length("yours");
    }

    /** They've turned round together, in a kiss that's the player's. */
    public static void turn(ServerPlayer p, int yaw) {
        Talk t = of(p);
        Duo d = Duo.of(p);
        if (t != null && t.yours && d != null && d.clip.equals("kiss.yours") && yaw >= 0 && yaw < 360) {
            d.face(yaw);
        }
    }

    /** They've put their mouth somewhere, or a hand. */
    public static void touch(ServerPlayer p, int where) {
        Talk t = of(p);
        if (t == null || !t.yours || where < 0 || where >= PLACES.length || where < STORM && (where == t.touched && p.tickCount - t.touchedAt < 240 || p.tickCount - t.touchedAt < 50)) {
            return;
        }
        t.touched = where;
        t.touchedAt = p.tickCount;
        String s = Tell.one("yours." + PLACES[where]);
        if (s != null) {
            say(p, Component.literal("~ " + t.fill(s)).withStyle(style(FEEL, true)));
        }
        if (where >= STORM) {
            t.storm(where);
        } else if (t.places.add(where)) {
            t.bond.love += 1;
            t.bond.heat(3);
        }
    }

    /** Neither of you was in charge of that. */
    private void storm(int what) {
        boolean first = this.places.add(what);
        String k = switch (PLACES[what]) { case "return" -> "storm.stop"; case "air" -> "storm.air"; case "again" -> "storm.again"; case "wild" -> "storm.wild"; case "enough" -> "storm.enough"; case "after" -> "storm.after"; case "letgo" -> "storm.letgo"; default -> ""; };
        if (!k.isEmpty()) {
            // there's no waiting for a turn in the middle of a kiss. and nobody says the same thing twice in one
            says(first ? Script.own(this.who, k) : Script.common(k));
        }
        if (what == STORM && first) {
            this.bond.heat(100);
            love(10);
            this.them.feel(Mood.LOVE);
            this.bond.mem.put("storm", "" + day(this.you));
            this.bond.fact(day(this.you), "a kiss got completely out of hand: you both lost your heads, kissed until neither of you could breathe, and stopped forehead to forehead, laughing. It was a kiss and nothing more, and you can't stop thinking about it");
        } else if (PLACES[what].equals("letgo")) {
            this.bond.trust = Mth.clamp(this.bond.trust + 4, -100, 100);
        }
        show();
    }

    /** Not this time. */
    private void parted(String why) {
        this.near = -1;
        this.nigh = this.again = false;
        this.telling.clear();
        this.open.clear();
        Net.to(this.you, "asked");
        Net.to(this.you, "met");
        switch (why) {
            case "turned" -> {
                Duo.play(this.you, this.them, "turn", 0);
                this.wait = 40;
                this.bond.fact(day(this.you), "the player tried to kiss you, and you weren't ready and turned your head");
                this.bond.heat(-10);
                love(-4);
                feelLater("{They} turn{s} {their} head. There's a hand on your chest, gently, keeping you where you are.".replace("{s}", "s"));
                speak(this.bond.hurt >= 50 ? "@turned.hurt" : this.bond.flags.contains("free") && Script.own(this.who, "turned.free") != null ? "@turned.free" : "@turned");
            }
            case "early" -> {
                Duo.play(this.you, this.them, "turn", 0);
                this.wait = 40;
                this.bond.heat(6);
                feelLater("Too soon. You both laugh, badly, at nothing.");
                speak("@early");
            }
            case "tease" -> {
                Duo.play(this.you, this.them, "almost.tease", 0);
                this.wait = 60;
                this.bond.heat(14);
                love(5);
                this.bond.fact(day(this.you), "the player nearly kissed you, and pulled away at the last moment, to tease you");
                this.them.feel(Mood.FLUSTERED);
                feelLater(Tell.one("almost.away"));
                speak("@tease");
                does("wait:10 stop tune:off");
            }
            case "broken" -> {
                Duo d = Duo.of(this.you);
                if (d != null) {
                    d.end();
                }
                this.bond.heat(14);
                if (this.bond.kisses == 0) {
                    this.bond.flags.add("almost");
                }
                this.bond.fact(day(this.you), "your lips were nearly touching, and something interrupted you");
                act(BROKE[this.you.getRandom().nextInt(BROKE.length)]);
                Script.Scene s = Script.get(this.who, "almost.again");
                if (s != null) {
                    // and afterwards, back to wherever you were: an evening out isn't over because of a gull
                    Script.Scene from = this.scene;
                    Runnable then = this.after;
                    int had = this.bond.kisses;
                    this.after = () -> {
                        this.scene = from;
                        this.after = then;
                        boolean met = this.bond.kisses > had;
                        if (jump(met ? "kissed" : "broken") || !met && jump("parted")) {
                            return;
                        }
                        if (met) {
                            afterwards();
                        } else if (from != null) {
                            this.line = from.lines.size();
                        } else {
                            over();
                        }
                    };
                    go(s);
                    return;
                }
            }
            case "broke" -> {
                Duo d = Duo.of(this.you);
                if (d != null) {
                    d.end();
                }
                this.bond.heat(12);
                this.bond.flags.add("almost");
                this.bond.fact(day(this.you), "you almost kissed, and something interrupted you");
                act(BROKE[this.you.getRandom().nextInt(BROKE.length)]);
                speak("@broke");
            }
            default -> {
                Duo d = Duo.of(this.you);
                if (d != null) {
                    d.end();
                }
                this.bond.heat(5);
                feelLater("You step back. It's harder than it should be.");
                speak("@back");
            }
        }
        if (!jump(why) && !jump("parted")) {
            this.line = this.scene == null ? 0 : this.scene.lines.size();
        }
    }

    /** What's being told while it happens, and how long it's been happening. */
    private final java.util.ArrayDeque<Tell.Told> telling = new java.util.ArrayDeque<>();
    private int told;

    private void tell(String moment) {
        this.telling.clear();
        this.told = 0;
        boolean first = moment.startsWith("kiss.") && !moment.equals("kiss.hand") && !moment.equals("kiss.forehead") && this.bond.kisses == 0;
        // the same quiet thing twice in one evening needn't be told twice
        if (moment.startsWith("kiss") || moment.equals("close") || moment.equals("almost") || this.often.merge("tell." + moment, 1, Integer::sum) <= 2) {
            this.telling.addAll(Tell.of(moment, this.who, first));
        }
    }

    private void tellOn() {
        if (this.telling.isEmpty()) {
            return;
        }
        if (Duo.of(this.you) == null) {
            this.telling.clear();
            return;
        }
        this.told++;
        if (this.telling.peek().tick() <= this.told) {
            String s = fill(this.telling.poll().text());
            say(this.you, Component.literal("~ " + s).withStyle(style(FEEL, true)));
            if (this.near < 0 && this.step < 0) {
                this.wait = Math.max(this.wait, (int) (reading(s) * 0.7f));
            }
        }
    }

    private void feelLater(String s) {
        say(this.you, Component.literal("~ " + fill(s)).withStyle(style(FEEL, true)));
        this.wait += 30;
    }

    private static final String[] BROKE = { "A gull lands on the sill, looks at you both, and screams.", "Somebody down the road shouts that the bread is burning.", "The lamp above you goes out, and you both jump.", "A cat walks between your feet as if you weren't there.",
            "Thunder, right overhead. You're suddenly standing a metre apart.", "\"There you are!\" somebody calls from the end of the street, and then, \"Oh. No. Carry on.\"" };

    // ------------------------------------------------------------------ dancing

    private void dance() {
        Duo d = Duo.of(this.you);
        if (d == null) {
            this.step = -1;
            return;
        }
        if (--this.left > 0) {
            if (this.left == 1 && this.leaning) {
                this.leaning = false;
            }
            return;
        }
        if (this.leaning) {
            // nothing was pressed
            this.leaning = false;
            missed();
        }
        if (this.step >= this.steps) {
            this.step = -1;
            Net.to(this.you, "met");
            if (!jump(this.right * 3 >= this.steps * 2 ? "good" : "poor")) {
                this.wait = 10;
            }
            return;
        }
        this.step++;
        this.want = this.you.getRandom().nextInt(4);
        this.left = Math.max(22, 38 - this.step * 2);
        this.leaning = true;
        CompoundTag t = new CompoundTag();
        t.putInt("dir", this.want);
        t.putInt("left", this.left);
        t.putInt("n", this.step);
        t.putInt("of", this.steps);
        Net.to(this.you, "step", t);
    }

    private int want;

    public static void step(ServerPlayer p, int dir) {
        Talk t = of(p);
        if (t == null || t.step < 0 || !t.leaning) {
            return;
        }
        t.leaning = false;
        if (dir == t.want) {
            t.right++;
            t.bond.heat(3);
            Net.to(p, "right");
            Duo d = Duo.of(p);
            if (d != null && t.right == 3) {
                Duo.play(p, t.them, "dance.near", 0.8f);
                t.feel("{They} come{s} closer, as if that were only part of the dance.".replace("{s}", "s"));
                t.wait = 0;
            } else if (d != null && t.right == 6) {
                Duo.play(p, t.them, "spin", 0);
                t.left = Math.max(t.left, 62);
                return;
            } else if (d != null && t.right == 7) {
                Duo.play(p, t.them, "dance.near", 0.8f);
            }
        } else {
            t.missed();
        }
        t.left = Math.min(t.left, 12);
    }

    private void missed() {
        Net.to(this.you, "wrong");
        if (this.you.getRandom().nextInt(2) == 0) {
            String[] s = { "You step on {their} foot. {They} pretend{s} you didn't.", "You go left. {They} go right. You meet again somewhere in the middle.", "\"Other left,\" {who} says into your shoulder." };
            say(this.you, Component.literal("* " + fill(s[this.you.getRandom().nextInt(3)].replace("{s}", "s"))).withStyle(style(GREY, true)));
        }
    }

    // ------------------------------------------------------------------ when nobody has said anything yet

    private void menu() {
        this.scene = null;
        this.after = null;
        boolean young = Hearts.of(this.you).young;
        // something they've been wanting to say, now that you know each other well enough
        Script.Scene must = young ? null : find("must");
        if (must != null && must.number("first", 0) >= 8) {
            this.after = this::menu;
            go(must);
            return;
        }
        List<Choice> l = new ArrayList<>();
        Bond b = this.bond;
        ItemStack held = this.you.getMainHandItem();
        l.add(new Choice("Talk for a while.", () -> chat("talk")));
        if (b.state != Bond.State.EX && !young) {
            l.add(new Choice("Flirt.", () -> chat("flirt")));
        }
        if (!held.isEmpty() && Gifts.good(held)) {
            l.add(new Choice("Give {them} " + Gifts.called(held) + ".", () -> Gifts.give(this, held)));
        }
        if ((b.love >= 45 || b.heat >= 25) && b.state != Bond.State.EX && !young) {
            l.add(new Choice(b.together() ? "\"Come out with me.\"" : "Ask {them} out.", this::out));
        }
        if (closer()) {
            l.add(new Choice("Step closer.", () -> close("")));
        }
        if (slowly()) {
            l.add(new Choice("Kiss {them} your own way.", () -> then("yours")));
        }
        if (!nearer().isEmpty()) {
            l.add(new Choice("Something else, close to {them}.", this::near));
        }
        if (!young && !grave().isEmpty()) {
            l.add(new Choice("Say something serious.", this::serious));
        }
        if (l.size() < 8 && b.state == Bond.State.MARRIED) {
            l.add(new Choice(this.them.following() ? "\"Wait for me here.\"" : "\"Come with me.\"", () -> {
                boolean on = !this.them.following();
                yours(on ? "\"Come with me.\"" : "\"Wait for me here.\"");
                speak(on ? "@follow" : "@stay");
                this.them.follow(on ? this.you : null);
                this.after = this::finish;
                over();
            }));
        }
        l.add(new Choice("Say goodbye.", this::bye));
        if (free()) {
            this.open.clear();
            this.ideas.clear();
            this.ideas.addAll(l);
            yourTurn();
            return;
        }
        ask(l);
    }

    private static final String[][] NEARER = { { "hands", "Take {their} hands." }, { "hug", "Hug {them}." }, { "dance", "\"Dance with me. Right here.\"" }, { "kisshand", "Kiss {their} hand." }, { "kissforehead", "Kiss {their} forehead." }, { "almost", "Almost kiss {them}." }, { "slow", "\"Kiss me. Slowly.\"" }, { "held", "\"Hold me. Don't let go.\"" }, { "glass", "\"Put your hand on the glass.\"" } };

    /** What else can be done with somebody who's standing this near. */
    private List<Choice> nearer() {
        List<Choice> l = new ArrayList<>();
        Map<String, String> can = can();
        for (String[] n : NEARER) {
            // the one or the other, or there'd be more of them than there are keys
            if (can.containsKey(n[0]) && !(n[0].equals("kisshand") && this.bond.kisses > 0)) {
                l.add(new Choice(n[1], () -> {
                    if (Set.of("hands", "hug", "dance", "kisshand", "kissforehead").contains(n[0])) {
                        Mind.Reply r = Wits.does(this, n[0]);
                        this.them.feel(r.mood());
                        lines(r.say());
                        love(r.love() * 2);
                        this.bond.heat(r.heat());
                        this.next = () -> happens(n[0]);
                    } else {
                        happens(n[0]);
                    }
                }));
            }
        }
        return l;
    }

    private void near() {
        List<Choice> l = nearer();
        l.add(new Choice("Never mind.", this::menu));
        ask(l);
    }

    /** Nobody's saying anything: it's for the player to go on. */
    private void yourTurn() {
        this.turn = true;
        this.idle = 0;
        Net.to(this.you, "turn", ways(this.open.isEmpty() ? this.ideas : this.open));
    }

    /** They let it go by without a word, and the evening goes on. */
    private void silence() {
        Choice c = this.open.get(0);
        for (Choice o : this.open) {
            if (!o.text().startsWith("\"")) {
                c = o;
            }
        }
        this.open.clear();
        this.turn = false;
        this.astray = 0;
        Net.to(this.you, "asked");
        if (c.text().startsWith("\"")) {
            act("You don't say anything.");
            c.quiet().run();
        } else {
            c.then().run();
        }
    }

    /** Whether you've been gone for so long that they'd run, and nothing's wrong between you. */
    private boolean missed(int away) {
        Bond b = this.bond;
        if (away < 3 || Hearts.of(this.you).young || !b.together() || b.love < 300 || b.kisses < 1 || b.hurt >= 20) {
            return false;
        }
        Script.Scene s = find("must");
        return s == null || s.number("first", 0) < 9;
    }

    /** You've been gone for days, and there's nothing that they'd rather say first. */
    private void reunion() {
        this.bond.heat(30);
        kissed("reunion");
        this.next = () -> {
            own("reunion");
            this.next = () -> {
                // and now whatever there was to say
                Script.Scene s = find("must");
                if (s != null) {
                    this.after = this::menu;
                    go(s);
                } else {
                    menu();
                }
            };
        };
    }

    /** Going isn't easy. Whether it takes them two more tries, this time. */
    private boolean lingers() {
        Bond b = this.bond;
        if (Hearts.of(this.you).young || !b.together() || b.kisses < 1 || b.love < 300 || b.heat < 30 || since("goodbye") < 1 || this.you.getRandom().nextInt(100) >= 65) {
            return false;
        }
        b.mem.put("goodbye", "" + day(this.you));
        kissed("goodbye");
        this.next = () -> {
            own("goodbye");
            finish();
        };
        return true;
    }

    private void bye() {
        yours("\"" + BYE[this.you.getRandom().nextInt(BYE.length)] + "\"");
        if (lingers()) {
            return;
        }
        speak(this.bond.together() ? "@bye.love" : this.bond.love >= 150 ? "@bye.warm" : "@bye");
        finish();
    }

    private boolean closer() {
        Bond b = this.bond;
        return !Hearts.of(this.you).young && (b.together() || b.kisses > 0 || b.love >= 90 || b.heat >= 30);
    }

    private static final String[] BYE = { "I should go.", "See you around.", "Until next time.", "I'll let you get on." };

    /** One of the scenes of this kind, unless they've had enough for today. */
    private void chat(String pool) {
        if (Mind.on(this.you) && this.you.tickCount >= this.silence && (find(pool) == null || this.you.getRandom().nextInt(2) == 0)) {
            think(pool.equals("flirt") ? "(The player gives you a long look and is about to flirt with you. Notice it, and say something that makes it easy for them.)" : "(The player wants to talk for a while. Start them off with something: a question, a story, or something on your mind, and not something you've talked about already.)");
            return;
        }
        // once it's like that, it's hardly ever about the weather
        Script.Scene s = pool.equals("flirt") && this.bond.heat >= 40 && this.you.getRandom().nextInt(100) < 70 ? find(pool, "flirt.burn") : null;
        if (s == null) {
            s = find(pool);
        }
        if (s == null) {
            s = again(pool);
        }
        this.bond.talks++;
        if (s == null) {
            speak("@tired");
            this.after = this::finish;
            this.scene = null;
            this.wait += 4;
            over();
            return;
        }
        this.after = this::menu;
        go(s);
    }

    void close(String how) {
        Script.Scene s = Script.get(this.who, this.bond.kisses == 0 ? "close.first" : "close");
        // those who are together don't walk off after a kiss
        this.after = this.bond.together() ? this::menu : this::finish;
        go(s);
    }

    /** Somewhere to go together, whatever the hour and the weather allow. */
    private List<Script.Scene> dates() {
        List<Script.Scene> l = new ArrayList<>();
        for (Script.Scene s : Script.all()) {
            if (s.pool().equals("date") && s.who == null && fits(s, day(this.you))) {
                l.add(s);
            }
        }
        return l;
    }

    private String title(Script.Scene s) {
        String t = Script.own(this.who, "title." + s.id.substring(5));
        return t == null ? s.id : t;
    }

    private void leave(Script.Scene s) {
        this.after = this::finish;
        this.bond.dateDay = day(this.you);
        go(s);
    }

    private void out() {
        List<Choice> l = new ArrayList<>();
        // the number keys go up to nine
        for (Script.Scene s : few(dates(), 8)) {
            l.add(new Choice(title(s), () -> leave(s)));
        }
        if (l.isEmpty()) {
            speak("@notnow");
            this.after = this::menu;
            over();
            return;
        }
        l.add(new Choice("Never mind.", this::menu));
        this.whither = true;
        ask(l);
    }

    /** Whether it's a list of places that's waiting for an answer. */
    private boolean whither;

    /** Whether they'd let you come that near. */
    private boolean nearly() {
        return this.bond.state != Bond.State.EX && closer() && would();
    }

    /** Whether it's come to that. */
    private boolean slowly() {
        return this.bond.kisses > 0 && this.bond.state != Bond.State.EX && closer() && would();
    }

    /** Whether they know that there's a screen, and you on the other side of it. */
    private static boolean wall() {
        return com.slowburn.Conf.WALL.get();
    }

    /** What can be done about the glass between you: the scene, how it's offered, and what it means. */
    private List<String[]> through() {
        List<String[]> l = new ArrayList<>();
        Bond b = this.bond;
        if (!wall() || Hearts.of(this.you).young || !b.flags.contains("wall") || b.state == Bond.State.EX || b.hurt >= 40) {
            return l;
        }
        l.add(new String[] { "held", "\"Hold me. Don't let go.\"", "you hold the player for a long time, and you breathe together" });
        l.add(new String[] { "glass", "\"Put your hand on the glass.\"", "you lay your hand flat against the inside of the player's screen, and they put theirs on it" });
        return l;
    }

    private static final java.util.regex.Pattern ALMOST = java.util.regex.Pattern.compile("(?i)\\b((almost|nearly) kiss|kiss (me|you) almost|tease (me|you)|make (me|you) wait|(don't|dont|do not) kiss me (yet|just yet)|who(('ll| will)? give|'s going to give|s) in first|a breath (away|apart)|noses? touch)");
    private static final java.util.regex.Pattern HEADLONG = java.util.regex.Pattern.compile("(?i)\\b((do not|don'?t) (you dare |ever )?stop( kissing( me)?)?\\W*$|kiss me (harder|again and again|like you mean it|breathless|until i can'?t breathe|senseless|hard|passionately|desperately|(with )?(more|all your) passion)|more (passion|passionate|intense|desperate)|i can'?t (hold (it )?back( any ?(more|longer))?|wait any ?(more|longer))\\W*$|(let'?s )?lose control|no (going|turning|way) back|point of no return|stop holding back)");
    private static final java.util.regex.Pattern LEADS = java.util.regex.Pattern.compile("(?i)\\b((let me|can i|could i|may i|i( want to|'ll| will| wanna|'d like to| would like to)) (just |gently |softly |slowly )?(kiss you|lead|(touch|hold|caress|stroke|cup|play with|feel|brush|run my (fingers|hands?) (through|over|along)) your (face|hair|cheeks?|forehead))|my own way|i kiss you)\\b");
    private static final java.util.regex.Pattern HELD = java.util.regex.Pattern.compile("(?i)\\b(hold me|hug me|cuddle|be held|in your arms)\\b"), TOUCH = java.util.regex.Pattern.compile("(?i)\\b(feel (your lips|your kiss|the kiss)|on my (own |real )*lips|kiss me[ ,.]*(very |really |so )?(slow|slowly|softly|gently|for real|so (that )?i can feel it))\\b"), GLASS = java.util.regex.Pattern.compile("(?i)\\b(hand|palm|fingers?|touch)\\b.*\\b(glass|screen)\\b");

    /** Asking for one of those in so many words. */
    private String asks(String text) {
        if (text.length() < 90 && nearly() && ALMOST.matcher(text).find()) {
            return "almost";
        }
        if (text.length() < 90 && slowly() && this.bond.heat >= 30 && HEADLONG.matcher(text).find()) {
            this.eager = true;
            return "yours";
        }
        if (text.length() < 90 && slowly() && LEADS.matcher(text).find()) {
            return "yours";
        }
        if (text.length() < 90 && slowly() && TOUCH.matcher(text).find()) {
            return "slow";
        }
        String what = text.length() > 90 ? "" : GLASS.matcher(text).find() ? "glass" : HELD.matcher(text).find() ? "held" : "";
        for (String[] g : through()) {
            if (g[0].equals(what)) {
                return what;
            }
        }
        return "";
    }

    private static final java.util.Map<java.util.UUID, Long> NOTICED = new HashMap<>();
    private static final String[] NOTICES = { "photo", "back", "late", "numbers", "still" };

    /** Something has happened on the player's side of the screen, and somebody's near enough to have noticed. */
    public static void notice(ServerPlayer p, int what) {
        long now = System.currentTimeMillis();
        if (!wall() || what < 0 || what >= NOTICES.length || now - NOTICED.getOrDefault(p.getUUID(), 0L) < 60000 || Duo.busy(p)) {
            return;
        }
        Person near = null;
        for (Person w : p.serverLevel().getEntitiesOfClass(Person.class, p.getBoundingBox().inflate(9))) {
            Bond b = Hearts.of(p).with(w.who());
            if (b.love >= 90 && b.hurt < 40 && b.state != Bond.State.EX && (near == null || w.distanceToSqr(p) < near.distanceToSqr(p)) && w.hasLineOfSight(p)) {
                near = w;
            }
        }
        if (near == null || of(p) != null && (of(p).them != near || !of(p).turn)) {
            return;
        }
        String key = "wall." + NOTICES[what], own = Script.own(near.who(), key);
        if (own == null) {
            return;
        }
        NOTICED.put(p.getUUID(), now);
        String[] any = own.split("\\|\\|");
        Talk t = new Talk(p, near);
        for (String part : any[p.getRandom().nextInt(any.length)].split("//")) {
            part = part.trim();
            if (part.startsWith("*")) {
                t.act(part.substring(1).trim());
            } else {
                t.speak(part);
            }
        }
        CompoundTag c = new CompoundTag();
        c.putInt("what", what);
        Net.to(p, "noticed", c);
    }

    /** What there is to be serious about, going by what's really happened: the scene, how it's offered, and what it means. */
    private List<String[]> weighty() {
        List<String[]> l = new ArrayList<>();
        Bond b = this.bond;
        if (b.hurt >= 20 && b.mem.containsKey("wrong")) {
            l.add(new String[] { "sorry", "Say sorry for " + b.mem.get("wrong") + ".", "the player has just said sorry for " + b.mem.get("wrong") + ", they mean it, and you forgive them" });
        }
        if ((b.state == Bond.State.CRUSH || b.state == Bond.State.FRIEND) && b.kisses > 0) {
            l.add(new String[] { "steady", "Ask {them} to be yours.", "the player asks you to be theirs, to be together, only the two of you" });
        }
        if (b.state == Bond.State.EX) {
            l.add(new String[] { "back", "Ask {them} for another chance.", "the player asks you for another chance" });
        }
        if (b.state == Bond.State.DATING && this.you.getMainHandItem().is(Reg.RING.get())) {
            l.add(new String[] { "propose", "Go down on one knee.", "the player asks you to marry them; there's a ring in their hand" });
        }
        if (b.state == Bond.State.ENGAGED) {
            l.add(new String[] { "wedding", "Get married. Now, with everybody there.", "the player wants to have the wedding now" });
        }
        if (b.love >= 220 && !b.flags.contains("said.love") && b.kisses > 0) {
            l.add(new String[] { "iloveyou", "Tell {them} that you love {them}.", "the player says 'I love you' for the first time" });
        }
        if (b.together()) {
            l.add(new String[] { "break", b.state == Bond.State.DATING ? "Break up with {them}." : "Tell {them} it's over.", "the player says plainly, and in earnest, that they want to break up with you" });
        }
        return l;
    }

    private List<Choice> grave() {
        List<Choice> l = new ArrayList<>();
        for (String[] g : weighty()) {
            l.add(new Choice(g[1], () -> one(g[0])));
        }
        return l;
    }

    /** Everything that could come of what's said next, by a name that the AI can use for it. */
    java.util.LinkedHashMap<String, String> can() {
        java.util.LinkedHashMap<String, String> m = new java.util.LinkedHashMap<>();
        if (this.kept != null) {
            return m;
        }
        Bond b = this.bond;
        if (!Hearts.of(this.you).young) {
            if ((b.together() || b.love >= 60 || b.heat >= 40) && b.hurt < 40 && b.state != Bond.State.EX) {
                m.put("hands", "you hold hands for a while, and it may turn into a kiss by itself");
                m.put("hug", "you hold each other, and it may turn into a kiss by itself");
                m.put("dance", "a slow dance, right here, to nothing, and it may turn into a kiss by itself");
                if (b.together() || b.love >= 90 || b.heat >= 50) {
                    m.put("kisshand", "the player kisses your hand");
                }
            }
            if (closer() && would()) {
                m.put("almost", "your noses touch and your lips nearly do, and you both stop there, to see who gives in first: when the player teases you, wants an almost kiss or wants to be made to wait, or by yourself, now and then, when you feel like teasing them");
                m.put("kiss", "you stand a breath away from each other, and it may become a kiss. Whenever the player asks for a kiss, goes for one or steps closer; and by yourself when neither of you can bear it any longer");
            }
            if (slowly()) {
                m.put("kissforehead", "a kiss on the forehead");
                m.put("yours", "the player kisses you, in their own way, with their hands on your face or in your hair, and you let them lead: whenever they'd like to be the one who kisses you, touches your face or strokes your hair");
                m.put("slow", "a long, very slow kiss, when the player asks for one like that, or when it has been building up for a while");
            }
            ItemStack held = this.you.getMainHandItem();
            if (!held.isEmpty() && Gifts.good(held)) {
                m.put("gift", "the player gives you " + Gifts.called(held) + ", which is in their hand; only if they offer it");
            }
            if ((b.love >= 45 || b.heat >= 25) && b.state != Bond.State.EX) {
                for (Script.Scene s : dates()) {
                    m.put("go:" + s.id.substring(5), "you go there together now: " + title(s));
                }
            }
            for (String[] g : through()) {
                m.put(g[0], g[2]);
            }
            for (String[] g : weighty()) {
                m.put(g[0], g[2]);
            }
            if (b.state == Bond.State.MARRIED) {
                m.put(this.them.following() ? "stay" : "follow", this.them.following() ? "you wait here for the player" : "you go with the player, wherever they're going");
            }
        }
        if (this.moment != null) {
            m.put("moment", "something happens between you that neither of you had planned: " + this.moment.lines.stream().filter(x -> x.kind() == '*' || x.kind() == '~').findFirst().map(x -> fill(x.text())).orElse("a look that goes on for too long"));
        }
        m.put("bye", "the player says goodbye, or has to go");
        return m;
    }

    /** Whether there's anywhere to go together just now. */
    boolean somewhere() {
        Bond b = this.bond;
        return (b.love >= 45 || b.heat >= 25) && b.state != Bond.State.EX && !Hearts.of(this.you).young && !dates().isEmpty();
    }

    /** Something that could happen by itself, going by how things are between you. */
    private Script.Scene moment;

    private Script.Scene moment() {
        if (Hearts.of(this.you).young || this.bond.state == Bond.State.EX || this.bond.hurt >= 30 || this.bond.heat < 20) {
            return null;
        }
        List<Script.Scene> l = new ArrayList<>();
        for (Script.Scene s : Script.all()) {
            // it begins by itself, or it isn't that kind of thing
            if (s.pool().equals("flirt") && (s.who == null || s.who == this.who) && !s.lines.isEmpty() && s.lines.get(0).kind() != '?' && fits(s, day(this.you))) {
                l.add(s);
                if (s.id.startsWith("flirt.burn")) {
                    l.add(s);
                    l.add(s);
                }
            }
        }
        return l.isEmpty() ? null : l.get(this.you.getRandom().nextInt(l.size()));
    }

    /** What the AI ought to know about things that can't happen yet. */
    String cannot() {
        Bond b = this.bond;
        StringBuilder s = new StringBuilder();
        if (Hearts.of(this.you).young || this.kept != null) {
            return "";
        }
        if (!closer() || !would()) {
            s.append("You aren't ready to be kissed yet. ");
        }
        if (b.state == Bond.State.DATING && !this.you.getMainHandItem().is(Reg.RING.get())) {
            s.append("If they ask you to marry them: they'd need a ring in their hand for that, and there isn't one. Tease them about it, kindly. ");
        }
        return s.toString();
    }

    /** The ways that a scene could go on from here, for the AI to choose the nearest. */
    String ways() {
        if (this.kept == null || this.kept.open().isEmpty()) {
            return "";
        }
        StringBuilder s = new StringBuilder();
        int n = 0;
        for (Choice c : this.kept.open()) {
            s.append(++n).append(". ").append(fill(c.text())).append(c.leads().isEmpty() ? "" : " -> what comes after that: " + c.leads()).append('\n');
        }
        return s.toString();
    }

    private void serious() {
        List<Choice> l = grave();
        l.add(new Choice("Never mind.", this::menu));
        ask(l);
    }

    // ------------------------------------------------------------------ when an AI answers for them

    /** Somebody has typed something, instead of picking it. */
    public static void said(ServerPlayer p, String text) {
        Talk t = of(p);
        text = Mind.clean(text, 240);
        if (t == null || text.isEmpty()) {
            return;
        }
        TYPES.add(p.getUUID());
        if (t.near >= 0 || t.step >= 0 || t.asking >= 0 || t.kept != null || !t.todo.isEmpty()) {
            say(p, Component.translatable("slowburn.busy", t.who.first()).withStyle(style(0x7F7784, true)));
            return;
        }
        t.say(text);
    }

    private void say(String text) {
        if (this.scene != null && (!this.open.isEmpty() || !Set.of("greet", "again", "talk", "flirt").contains(this.scene.pool()))) {
            // a date goes on afterwards from where it was
            this.kept = new Kept(this.scene, this.line, this.after, new ArrayList<>(this.open));
        }
        // a list of places, say, and nothing that's going on
        List<Choice> list = this.whither && this.scene == null ? new ArrayList<>(this.open) : List.of();
        this.whither = false;
        this.open.clear();
        this.turn = false;
        Net.to(this.you, "asked");
        this.scene = null;
        this.after = null;
        this.next = null;
        this.todo.clear();
        this.wait = 0;
        this.ideas.clear();
        this.typed = text;
        yours("\"" + text + "\"");
        this.wait = 0;
        Hearts.Heart h = Hearts.of(this.you);
        if (Wits.trouble(text)) {
            // this isn't a game any more, and nobody needs an AI to know that either
            this.them.feel(Mood.SAD);
            speak("@care");
            say(this.you, Component.translatable("slowburn.care").withStyle(style(0x9FD8C0, false)));
            this.next = this::back;
            return;
        }
        if (Mind.young(text) && !h.young) {
            friends(h);
        }
        if (Mind.tooFar(text)) {
            // it isn't that kind of story, and nobody needs an AI to say so
            speak(h.young ? "@limit.young" : "@limit");
            this.them.feel(Mood.SMIRK);
            this.heard.remove(this.heard.size() - 2);
            this.next = this::back;
            return;
        }
        if (!list.isEmpty()) {
            int n = Wits.nearest(text, list.stream().map(c -> fill(c.text())).toList(), list.stream().map(Choice::leads).toList());
            if (n > 0) {
                this.next = () -> list.get(n - 1).told().run();
                return;
            }
        }
        String asks = this.kept == null ? asks(text) : "";
        if (!asks.isEmpty()) {
            this.next = () -> then(asks);
            return;
        }
        think("The player says to you: \"" + text + "\"");
    }

    /** Nobody who isn't grown up is in a romance here, whatever they were in the middle of. */
    private void friends(Hearts.Heart h) {
        h.befriend(this.you);
        this.kept = null;
        Duo d = Duo.of(this.you);
        if (d != null) {
            d.end();
        }
        tune("off");
        Town.of(this.you.serverLevel()).guests(this.you.serverLevel(), this.them, true);
        act("From now on, everybody in Lantern Bay is your friend, and only your friend. That's a good thing to be.");
    }

    /** On with what they were doing, if they were doing something. */
    private void back() {
        Kept k = this.kept;
        this.kept = null;
        if (k == null) {
            menu();
            return;
        }
        this.scene = k.scene();
        this.line = k.line();
        this.after = k.after();
        if (!k.open().isEmpty()) {
            ask(k.open());
        }
    }

    /** Without an AI: what they've said is one of the ways to go on, or something that can be answered as it is. */
    private void local(String text) {
        Kept k = this.kept;
        if (k != null && !k.open().isEmpty() && !Wits.stops(this, text)) {
            List<String> ways = new ArrayList<>(), leads = new ArrayList<>();
            for (Choice c : k.open()) {
                ways.add(fill(c.text()));
                leads.add(c.leads());
            }
            int n = Wits.nearest(text, ways, leads);
            if (n > 0 || !Wits.matters(this, text)) {
                this.kept = null;
                this.astray = 0;
                this.scene = k.scene();
                this.line = k.line();
                this.after = k.after();
                k.open().get(Math.max(0, n - 1)).told().run();
                return;
            }
        }
        takes(Wits.answer(this, text, k != null), true);
    }

    /** What's said and done in one go, one thing after another. */
    private void lines(String all) {
        boolean first = true;
        for (String part : all.split("//")) {
            part = part.trim();
            boolean act = part.startsWith("*");
            part = act ? part.substring(1).trim() : part.startsWith(":") ? part.substring(1).trim() : part;
            if (part.isEmpty()) {
                continue;
            }
            if (!first) {
                this.todo.add((act ? "*" : ":") + part);
            } else if (act) {
                act(part);
            } else {
                speak(part);
            }
            first = false;
        }
    }

    /** Ask the AI, and wait. */
    private void think(String what) {
        this.scene = null;
        this.about = what;
        this.asked = 0;
        this.moment = this.kept == null && !this.coming ? moment() : null;
        if (!Mind.on(this.you)) {
            String text = this.typed;
            this.wait = 9 + Math.min(22, text.length() / 3);
            this.next = () -> local(text);
            return;
        }
        this.asking = Mind.ask(this, what);
        CompoundTag t = new CompoundTag();
        t.putString("who", this.who.first());
        t.putInt("colour", this.who.colour);
        Net.to(this.you, "thinking", t);
    }

    static void answered(ServerPlayer p, int id, String text) {
        Talk t = of(p);
        if (t == null || t.asking < 0 || t.asking != id) {
            return;
        }
        t.asking = -1;
        Net.to(p, "thought");
        Mind.Reply r = Mind.read(text);
        if (r == null) {
            t.silence = p.tickCount + 1200;
            t.stuck();
        } else {
            t.takes(r, false);
        }
    }

    /** Until when there's no use in asking an AI that has just not answered for something to start with. */
    private int silence;

    /** No answer, or not one that could be used: what's written down has to do. */
    private void stuck() {
        if (this.about.startsWith("The player says")) {
            // then they'll have to think for themselves
            local(this.typed);
            return;
        }
        this.after = this::menu;
        if (this.coming) {
            this.coming = false;
            fallback();
            return;
        }
        if (free() && this.about.contains("walks up")) {
            // it's only the one answer that went wrong
            speak(this.bond.hurt >= 40 ? "@hurt" : this.bond.together() ? "@hello.love" : "@hello");
            this.next = this::menu;
            return;
        }
        boolean flirt = this.about.contains("flirt") && !Hearts.of(this.you).young;
        Script.Scene s = this.about.contains("walks up") ? find("greet") : flirt ? find("flirt") : find("talk");
        if (s == null) {
            s = again(flirt ? "flirt" : "talk");
        }
        if (s == null) {
            menu();
        } else {
            go(s);
        }
    }

    /** What their body can do just now: less when they're sitting beside you, and nothing that takes two with somebody who wouldn't. */
    List<Deeds.Deed> deeds() {
        Duo d = Duo.of(this.you);
        Bond b = this.bond;
        boolean busy = d != null && !d.clip.startsWith("near.") && !d.clip.equals("hands") && !d.clip.equals("forehead") && !d.clip.equals("look") && !d.clip.equals("close"), young = Hearts.of(this.you).young;
        List<Deeds.Deed> l = new ArrayList<>();
        for (Deeds.Deed e : Deeds.ALL) {
            boolean ok = !busy;
            if (e.both()) {
                int love = switch (e.word()) {
                    case "shoulder" -> 20;
                    case "lean" -> 35;
                    case "collar", "hands" -> 60;
                    case "hair", "whisper" -> 80;
                    case "cheek" -> 100;
                    case "pull" -> 260;
                    default -> 150;
                };
                ok &= !young && b.hurt < 40 && b.state != Bond.State.EX && (b.together() || b.love >= love || b.heat >= Math.min(60, love * 2 / 3));
            }
            if (ok) {
                l.add(e);
            }
        }
        return l;
    }

    /** What they do as they say it. It's always the same thing that's told and that's seen. */
    private void deed(String s) {
        this.wants = "";
        Duo d = Duo.of(this.you);
        Deeds.Deed e = Deeds.of(s, deeds());
        if (e == null || !e.both() || Deeds.KISS.matcher(s).find()) {
            java.util.LinkedHashMap<String, String> can = can();
            // some things are more than a gesture
            this.wants = Deeds.KISS.matcher(s).find() && can.containsKey("kiss") ? "kiss" : Deeds.HUG.matcher(s).find() && can.containsKey("hug") ? "hug" : Deeds.DANCE.matcher(s).find() && can.containsKey("dance") ? "dance" : "";
            if (!this.wants.isEmpty()) {
                e = null;
            }
        }
        if (e == null) {
            if (d != null && d.clip.startsWith("near.") && (this.them.mood() == Mood.CROSS || this.them.mood() == Mood.COLD || this.them.mood() == Mood.SAD)) {
                d.end();
            }
            return;
        }
        if (e.both()) {
            Duo.play(this.you, this.them, e.clip(), 0);
        } else {
            if (d != null) {
                d.end();
            }
            this.them.act(e.clip(), e.ticks());
        }
        String how = Tell.one("deed." + e.word());
        if (how != null) {
            act(how);
        }
    }

    /** Whether they can't wait for the end of their own sentence. Only somebody who's with you, whose heart's going that hard; and not every day. */
    private boolean bursts(Mind.Reply r) {
        Bond b = this.bond;
        if (r.say().contains("//") || !b.together() || b.kisses < 2 || b.heat < 55 || b.hurt >= 15 || this.kept != null || this.coming || Hearts.of(this.you).young || r.care() || r.young() || r.love() < 3 || NO.matcher(r.say()).find() || r.say().split("\\s+").length < 6 || !r.does().isEmpty() && !r.does().equals("nothing") && !r.does().equals("kiss")) {
            return false;
        }
        return this.you.getRandom().nextInt(100) < 24 + b.heat / 4 && rations("burstday", 3);
    }

    /** Nothing's as good if it happens all the time: so many times a day, and no more. */
    private boolean rations(String what, int most) {
        String today = day(this.you) + "x", had = this.bond.mem.getOrDefault(what, "");
        int n = had.startsWith(today) ? had.length() - today.length() : 0;
        if (n >= most) {
            return false;
        }
        this.bond.mem.put(what, (n == 0 ? today : had) + "x");
        return true;
    }

    /** Whether they'd come up to you, or look up when you come, only to be kissed. */
    private boolean steals(int chance) {
        Bond b = this.bond;
        return !Hearts.of(this.you).young && b.together() && b.love >= 200 && b.kisses > 2 && b.hurt < 15 && would() && this.you.getRandom().nextInt(100) < chance + b.heat / 4 && rations("stealday", 4);
    }

    /** No hello, and no excuse. */
    private void steal() {
        this.them.feel(Mood.LOVE);
        String s = Tell.one("steal");
        if (s != null) {
            act(s);
        }
        this.bond.heat(10);
        this.wait = Math.max(this.wait, 26);
        this.next = () -> {
            this.last = this.you.serverLevel().isRainingAt(this.you.blockPosition().above(2)) ? "rain" : this.bond.heat >= 45 ? "sudden" : "peck";
            kissed(this.last);
            this.next = () -> {
                own("steal");
                this.next = this::menu;
            };
        };
    }

    /** A hand, a hug, a dance: when it's like that between you, it doesn't stay at that. */
    private void spills(String what, String how, String end) {
        Bond b = this.bond;
        boolean on = slowly() && b.love >= 150 && b.heat >= 35 && b.hurt < 15 && !Hearts.of(this.you).young && this.kept == null && this.you.getRandom().nextInt(100) < 20 + b.heat / 2;
        does(how + (on ? "" : " " + end));
        if (!on) {
            return;
        }
        this.next = () -> {
            String s = Tell.one("leads." + what);
            if (s != null) {
                feel(s);
            }
            this.wait = Math.max(this.wait, 34);
            this.next = () -> {
                this.last = this.you.serverLevel().isRainingAt(this.you.blockPosition().above(2)) ? "rain" : what.equals("dance") && this.you.getRandom().nextInt(2) == 0 ? "dip" : b.heat >= 65 ? "sudden" : "deep";
                kissed(this.last);
                this.next = () -> {
                    String[] said = { ":@after", ":@after.deep", ":@burn.close", "mood:love", "mood:flustered" };
                    this.todo.addAll(List.of("tune:off", "clip:forehead", "wait:36", rations("leadsday", 1) ? ":@leads" : said[this.you.getRandom().nextInt(said.length)], "wait:30", "stop"));
                    this.next = this::back;
                };
            };
        };
    }

    /** As far as they got. */
    private static String cut(String s) {
        String[] w = s.trim().split("\\s+");
        int n = Math.max(3, Math.min(w.length - 2, (int) (w.length * 0.6)));
        return String.join(" ", java.util.Arrays.copyOf(w, n)).replaceAll("[.,;:!?]+$", "") + " -";
    }

    /** Something that they've as good as said they'd do. */
    private String wants = "";
    private static final java.util.regex.Pattern NO = java.util.regex.Pattern.compile("(?i)^\\W*(no|not|don't|stop|wait|later|nope)\\b|\\b(not (yet|now|here|today|like this)|slow down|another time|maybe later|ask me (again|later))\\b|\\bi (can't|won't|shouldn't)\\b(?!.{0,14}\\b(wait|stop|say no|help|resist|think|breathe|believe|look away)\\b)");

    static boolean refuses(String s) {
        return NO.matcher(s).find();
    }

    private static final java.util.regex.Pattern P_HANDS = java.util.regex.Pattern.compile("(?i)\\b(hold|take|give me|squeeze)\\b.{0,12}\\b(hands?)\\b"), P_HUG = java.util.regex.Pattern.compile("(?i)\\b(hug|cuddle|hold (you|me)|come here)\\b"), P_DANCE = java.util.regex.Pattern.compile("(?i)\\b(dance)\\b"), P_KISS = java.util.regex.Pattern.compile("(?i)\\bkiss\\b");

    /** What the player has asked for, if it's one of those things, and it can happen. */
    private String asked(java.util.Map<String, String> can) {
        return asked(this.about, can);
    }

    static String asked(String s, java.util.Map<String, String> can) {
        String w = P_KISS.matcher(s).find() ? "kiss" : P_HANDS.matcher(s).find() ? "hands" : P_HUG.matcher(s).find() ? "hug" : P_DANCE.matcher(s).find() ? "dance" : "";
        return can.containsKey(w) && !NOT.matcher(s).find() ? w : "";
    }

    private static final java.util.regex.Pattern NOT = java.util.regex.Pattern.compile("(?i)\\b(don'?t|do not|didn'?t|not|never|stop|no more|won'?t|why|did|when|if|who|first|ever|was|how|what|last)\\b.{0,24}\\b(kiss|hug|hold|hands?|dance|touch)");

    private static final java.util.regex.Pattern LEAVING = java.util.regex.Pattern.compile("(?i)\\b(bye|goodbye|good ?night|see (you|ya|u)|(gotta|got to|have to|need to|must|should|'ll|will) (go|leave|run|sleep)|(i'?m|i am) (leaving|off)|farewell|later)\\b");

    /** What's made of an answer, whoever thought of it: an AI, or the town itself. */
    private void takes(Mind.Reply r, boolean written) {
        Hearts.Heart h = Hearts.of(this.you);
        if (r.young() && !h.young) {
            friends(h);
        }
        java.util.LinkedHashMap<String, String> can = can();
        this.them.feel(h.young && (r.mood() == Mood.LOVE || r.mood() == Mood.FLUSTERED) ? Mood.WARM : r.mood());
        // some things have an answer of their own, and it isn't a short one
        boolean own = !r.care() && can.containsKey(r.does()) && Set.of("steady", "back", "propose", "wedding", "iloveyou", "break", "gift").contains(r.does());
        if (!own) {
            deed(r.act());
            String line = written ? r.say() : r.say().startsWith("@") ? r.say().substring(1) : r.say();
            if (bursts(r)) {
                // there was more of that sentence, and it'll have to wait
                speak(cut(line));
                this.wait = Math.min(this.wait, 16);
                this.next = () -> {
                    this.last = "sudden";
                    kissed("sudden");
                    this.next = () -> {
                        // what they were going to say is gone for good
                        this.todo.addAll(List.of("clip:forehead", "wait:36", ":@after.deep", "wait:30", "stop"));
                        this.next = this::back;
                    };
                };
                if (!r.remember().isEmpty()) {
                    this.bond.fact(day(this.you), r.remember());
                }
                love(Math.max(0, r.love()) * 2);
                return;
            }
            if (written) {
                lines(line);
            } else {
                speak(line);
            }
            Duo d = Duo.of(this.you);
            if (d != null && d.clip.equals("near.whisper")) {
                // and then you can see their face again
                does("wait:70 clip:near.lean");
            }
        }
        if (r.care()) {
            say(this.you, Component.translatable("slowburn.care").withStyle(style(0x9FD8C0, false)));
            this.next = this::back;
            return;
        }
        if (!h.young) {
            int love = r.love(), heat = r.heat();
            if (!written && !this.typed.isEmpty() && !r.care() && !Mind.tooFar(this.typed)) {
                // an AI can be a hard marker. What's kindly meant always counts for something, and it takes more than a clumsy line to lose any
                Wits.Worth w = Wits.worth(this, this.typed);
                Wits.note(this, this.typed);
                if (w.unkind()) {
                    love = Math.min(love, 0);
                } else {
                    love = love <= -5 ? love + 2 : Math.max(love + 1, w.love());
                    heat = heat <= -6 ? heat : Math.max(heat, w.heat());
                }
            }
            // a good line counts for more than an ordinary one
            love(love > 0 ? written ? love * 2 : love * 5 / 2 : love);
            this.bond.heat(heat > 0 ? heat * 3 / 2 : heat);
            if (love < -3) {
                this.bond.hurt = Math.min(100, this.bond.hurt + 8);
                this.bond.mem.put("wrong", "what you said");
            }
        } else {
            this.bond.love(Math.max(0, Math.min(3, r.love())));
        }
        if (!r.remember().isEmpty()) {
            this.bond.fact(day(this.you), r.remember());
        }
        if (this.kept != null && r.does().equals("bye") && LEAVING.matcher(this.typed).find()) {
            // nobody has to stay for the end of a question
            this.kept = null;
            can = can();
        }
        Kept k = this.kept;
        if (k != null) {
            boolean fits = r.pick() >= 1 && r.pick() <= k.open().size();
            if (fits || !k.open().isEmpty() && ++this.astray >= 2) {
                // what they said was one of the ways to go on, or near enough
                this.next = () -> {
                    this.kept = null;
                    this.astray = 0;
                    this.scene = k.scene();
                    this.line = k.line();
                    this.after = k.after();
                    k.open().get(fits ? r.pick() - 1 : 0).quiet().run();
                };
            } else {
                this.next = this::back;
            }
            return;
        }
        // whoever has only just come up to you waits for an answer first
        String what = can.containsKey(r.does()) && !this.coming ? r.does() : "";
        if (what.isEmpty() && !this.coming && !r.care() && !written) {
            // they've written that they do it, or you've asked and they haven't said no: then it happens
            what = !this.wants.isEmpty() ? this.wants : r.love() > 0 && !refuses(r.say()) ? asked(can) : "";
        }
        if (written && what.isEmpty() && !this.coming) {
            what = r.does().equals("nothing") ? "" : r.does();
        }
        if (what.isEmpty() && !this.coming && !r.care() && r.love() > 0 && !r.say().trim().endsWith("?") && ++this.calm >= 2 && this.moment != null && this.you.getRandom().nextInt(100) < 24 + this.bond.heat / 2) {
            // it's been building up for a while
            what = "moment";
        }
        String then = what;
        this.coming = false;
        this.next = () -> happens(then);
    }

    /** What comes of it: a hand, a kiss, an evening somewhere. */
    private void happens(String what) {
        this.next = this::back;
        if (what.startsWith("go:")) {
            Script.Scene s = Script.get(this.who, "date." + what.substring(3));
            if (s != null) {
                this.next = null;
                leave(s);
                if (!s.lines.isEmpty() && s.lines.get(0).text().equals("@yes")) {
                    // they've said so already, in their own words
                    this.line = 1;
                }
            }
            return;
        }
        switch (what) {
            case "hands" -> spills(what, "clip:hands wait:70", "stop");
            case "hug" -> spills(what, "clip:hug wait:84", "stop");
            case "dance" -> spills(what, "tune:waltz clip:dance.near/0.8 wait:150", "tune:off stop");
            case "kiss" -> {
                this.next = null;
                close("");
            }
            case "kisshand" -> spills(what, "clip:kiss.hand wait:80", "stop");
            case "kissforehead" -> spills(what, "clip:kiss.forehead wait:80", "stop");
            case "stop" -> does("stop wait:10");
            case "forgive" -> does("sorry mood:shy");
            case "talk", "flirt" -> {
                this.next = null;
                chat(what);
            }
            case "out" -> {
                this.next = null;
                out();
            }
            case "moment" -> {
                if (this.moment != null) {
                    this.next = null;
                    this.calm = 0;
                    this.after = this::menu;
                    go(this.moment);
                }
            }
            case "gift" -> {
                this.next = null;
                Gifts.give(this, this.you.getMainHandItem());
            }
            case "sorry" -> {
                does("sorry trust+6 mood:shy");
                this.bond.fact(day(this.you), "the player said sorry, and meant it, and you forgave them");
            }
            case "held", "slow", "yours", "glass", "almost" -> {
                this.next = null;
                then(what);
            }
            case "propose" -> {
                this.next = null;
                this.auto = 1;
                one(what);
            }
            case "steady", "back", "wedding", "iloveyou", "break" -> {
                this.next = null;
                one(what);
            }
            case "follow", "stay" -> {
                this.them.follow(what.equals("follow") ? this.you : null);
                finish();
            }
            case "bye" -> {
                if (!lingers()) {
                    finish();
                }
            }
            default -> {
            }
        }
    }

    void one(String id) {
        this.after = this::finish;
        Script.Scene s = Script.get(this.who, id);
        if (s == null) {
            menu();
        } else {
            go(s);
        }
    }

    void then(String id) {
        this.after = this::menu;
        Script.Scene s = Script.get(this.who, id);
        if (s == null) {
            menu();
        } else {
            go(s);
        }
    }

    Bond bond() {
        return this.bond;
    }

    /** Something said in passing, without stopping. */
    public static void murmur(ServerPlayer p, Person w, Bond b) {
        if (of(p) != null || Duo.busy(p) || b.talkDay < 0) {
            return;
        }
        String key = b.mem.containsKey("side") && !b.together() && p.getRandom().nextInt(2) == 0 ? "friend" : b.hurt < 40 && !b.together() && Gossip.scandal(p) && p.getRandom().nextInt(2) == 0 ? "pass.scandal" : b.hurt >= 40 ? "pass.hurt" : b.state == Bond.State.EX ? "pass.ex" : b.together() ? "pass.love" : b.state == Bond.State.CRUSH ? "pass.crush" : "pass";
        String s = Script.own(w.who(), key);
        if (s == null) {
            return;
        }
        if (key.equals("friend")) {
            s = s.replace("{rival}", b.mem.get("side"));
        }
        String[] any = s.split("//");
        Talk t = new Talk(p, w);
        String one = any[p.getRandom().nextInt(any.length)].trim();
        if (one.startsWith("*")) {
            t.act(one.substring(1).trim());
        } else {
            t.speak(one);
        }
    }

    /** Said out loud by somebody who's only standing there. */
    static void aside(ServerPlayer p, Person w, String what) {
        new Talk(p, w).speak(what);
    }

    /** Being hit isn't something they forget by the evening. */
    public static void struck(ServerPlayer p, Person w) {
        Bond b = Hearts.of(p).with(w.who());
        Talk t = of(p);
        if (t != null) {
            t.finish();
        }
        b.love(-20);
        b.heat = 0;
        b.hurt = Math.min(100, b.hurt + 25);
        b.mem.put("wrong", "hitting {them}");
        b.fact(day(p), "the player hit you, for no reason you know of");
        w.feel(Mood.CROSS);
        new Talk(p, w).speak("@struck");
    }

    /** What the diary says about somebody. */
    static String note(Who w, Bond b) {
        if (b.talkDay < 0) {
            return "";
        }
        String k = switch (b.state) {
            case STRANGER -> "0";
            case FRIEND -> b.heat >= 30 ? "2" : "1";
            case CRUSH -> b.kisses > 0 ? "4" : "3";
            case DATING -> "5";
            case ENGAGED -> "6";
            case MARRIED -> "7";
            case EX -> "8";
        };
        String s = Script.own(w, "note." + k);
        return s == null ? "" : s.replace("{who}", w.first()).replace("{they}", w.they()).replace("{them}", w.them()).replace("{their}", w.their());
    }
}
