package com.slowburn.love;

import com.slowburn.person.Mood;
import com.slowburn.person.Person;
import com.slowburn.person.Who;
import com.slowburn.world.Town;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Nothing stays secret for long: who saw you with whom, what they thought of it, and who they told. */
public final class Gossip {
    /** Something that's going round: who with, what was seen, when, and who has heard it so far. */
    static final class Rumour {
        final Who with;
        final int day;
        final String what;
        int knows;

        Rumour(Who with, int day, String what, int knows) {
            this.with = with;
            this.day = day;
            this.what = what;
            this.knows = knows;
        }

        boolean has(Who w) {
            return (this.knows >> w.ordinal() & 1) != 0;
        }

        void tell(Who w) {
            this.knows |= 1 << w.ordinal();
        }
    }

    /** Who tells whom first. */
    private static final Map<Who, Who> FRIENDS = Map.of(Who.MIRA, Who.OREN, Who.OREN, Who.MIRA, Who.JUNO, Who.RAF, Who.RAF, Who.JUNO, Who.DEV, Who.ISLA, Who.ISLA, Who.DEV, Who.THEO, Who.WREN, Who.WREN, Who.THEO, Who.CASS, Who.NADIA, Who.NADIA, Who.CASS);

    /** Somebody is being kissed, held or danced with. Whoever is near enough to see it does. */
    static void seen(ServerPlayer p, Person with, String what) {
        Hearts.Heart h = Hearts.of(p);
        ServerLevel level = p.serverLevel();
        boolean kiss = what.startsWith("kiss");
        if (h.young) {
            return;
        }
        int today = Talk.day(p), said = 0;
        String how = kiss ? "kissing" : what.startsWith("dance") ? "dancing very close with" : what.startsWith("hug") ? "in the arms of" : "hand in hand with";
        Rumour r = null;
        for (Rumour o : h.rumours) {
            if (o.with == with.who() && today - o.day < 3) {
                r = o;
            }
        }
        for (Person w : level.getEntitiesOfClass(Person.class, new AABB(p.blockPosition()).inflate(kiss ? 30 : 18), w -> w != with && w.isAlive() && !w.act().equals("one.sleep") && !w.held && !Talk.busy(w))) {
            if (w.who() == with.who() || !w.hasLineOfSight(p) && !w.hasLineOfSight(with)) {
                continue;
            }
            Bond b = h.with(w.who());
            w.getLookControl().setLookAt(p, 60, 60);
            if (r == null) {
                r = new Rumour(with.who(), today, how, 0);
                h.rumours.add(r);
            }
            boolean new_ = !r.has(w.who());
            r.tell(w.who());
            if (b.state == Bond.State.EX || b.talkDay < 0 && !kiss) {
                continue;
            }
            if (b.together()) {
                // with their own eyes
                b.mem.put("rival", with.who().first());
                b.mem.put("wrong", how + " " + with.who().first());
                if (b.flags.add("caught")) {
                    b.hurt = Math.min(100, b.hurt + (kiss ? 45 : 25));
                    b.trust -= 25;
                    b.fact(today, "you saw the player " + how + " " + with.who().first() + ", with your own eyes, while you were together");
                    w.feel(Mood.STARTLED);
                    w.act("", 0);
                    w.after(p);
                    Talk.aside(p, w, "@saw.love");
                }
                said++;
            } else if (b.state == Bond.State.CRUSH || b.love >= 200) {
                b.mem.put("rival", with.who().first());
                if (new_) {
                    b.hurt = Math.min(100, b.hurt + 14);
                    b.heat(6);
                    b.flags.add("knows");
                    b.fact(today, "you saw the player " + how + " " + with.who().first() + ", and it hurt more than you'd have thought");
                    w.feel(Mood.SAD);
                    w.away(p);
                    if (said++ < 2) {
                        Talk.aside(p, w, "@saw.crush");
                    }
                }
            } else if (new_ && kiss) {
                b.mem.put("rival", with.who().first());
                b.mem.put("gossip", "you and " + with.who().first());
                b.fact(today, "you happened to see the player " + how + " " + with.who().first());
                w.feel(Mood.HAPPY);
                w.act(p.getRandom().nextBoolean() ? "one.laugh" : "one.wave", 60);
                if (said++ < 2) {
                    Talk.aside(p, w, "@saw");
                }
            }
        }
        if (kiss && r == null && Town.of(level).near(p.position(), "square", 90) && level.canSeeSky(p.blockPosition()) && !Town.of(level).near(p.position(), "cottage", 9) && p.getRandom().nextInt(100) < 45) {
            // there's always a window
            h.rumours.add(new Rumour(with.who(), today, how, 0));
            Talk.say(p, Component.translatable("slowburn.window").withStyle(Talk.style(Talk.GREY, true)));
        }
        while (h.rumours.size() > 12) {
            h.rumours.remove(0);
        }
    }

    /** A new day: people have met, and they've talked. */
    static void morning(ServerLevel level, ServerPlayer p, int today) {
        Hearts.Heart h = Hearts.of(p);
        h.rumours.removeIf(r -> today - r.day > 14);
        for (Rumour r : h.rumours) {
            for (Who w : Who.values()) {
                if (r.has(w) || w == r.with) {
                    continue;
                }
                Bond b = h.with(w);
                int chance = r.knows == 0 ? 22 : r.has(FRIENDS.get(w)) ? 70 : 34;
                if (b.talkDay < 0 || p.getRandom().nextInt(100) >= chance) {
                    continue;
                }
                r.tell(w);
                b.mem.put("rival", r.with.first());
                String from = r.has(FRIENDS.get(w)) ? FRIENDS.get(w).first() : "somebody at the market";
                b.fact(today, "you heard from " + from + " that the player was seen " + r.what + " " + r.with.first());
                if (b.together()) {
                    b.flags.add("heard");
                    b.hurt = Math.min(100, b.hurt + 25);
                    b.mem.put("wrong", r.what + " " + r.with.first());
                    if (h.own() == w && h.with(w).state == Bond.State.MARRIED) {
                        Person s = Town.find(level, w);
                        if (s != null) {
                            s.after(p);
                        }
                    }
                } else if (b.state == Bond.State.CRUSH) {
                    b.flags.add("knows");
                    b.hurt = Math.min(100, b.hurt + 8);
                } else if (b.state != Bond.State.EX) {
                    b.mem.put("gossip", "you and " + r.with.first());
                }
            }
        }
        // whoever has been hurt has friends
        for (Who w : Who.values()) {
            Bond b = h.with(w);
            if (b.hurt >= 60 && b.state != Bond.State.STRANGER) {
                Bond f = h.with(FRIENDS.get(w));
                if (!f.together() && f.talkDay >= 0 && f.state != Bond.State.EX) {
                    f.mem.put("side", w.first());
                    f.trust -= 4;
                }
            } else {
                h.with(FRIENDS.get(w)).mem.remove("side", w.first());
            }
        }
    }

    /** With more than one at a time, everybody in the street has something to say about it. */
    static boolean scandal(ServerPlayer p) {
        int n = 0;
        Hearts.Heart h = Hearts.of(p);
        for (Rumour r : h.rumours) {
            n += Integer.bitCount(r.knows) >= 2 ? 1 : 0;
        }
        return n >= 2;
    }

    /** What the AI should know that this one has heard. */
    static String heard(ServerPlayer p, Who w) {
        StringBuilder s = new StringBuilder();
        for (Rumour r : Hearts.of(p).rumours) {
            if (r.has(w) && r.with != w) {
                s.append("- People say that the player was seen ").append(r.what).append(' ').append(r.with.first()).append(" on day ").append(r.day + 1).append(".\n");
            }
        }
        return s.toString();
    }

    static ListTag save(List<Rumour> all) {
        ListTag l = new ListTag();
        for (Rumour r : all) {
            CompoundTag t = new CompoundTag();
            t.putInt("with", r.with.ordinal());
            t.putInt("day", r.day);
            t.putInt("knows", r.knows);
            t.putString("what", r.what);
            l.add(t);
        }
        return l;
    }

    static List<Rumour> load(CompoundTag t) {
        List<Rumour> l = new ArrayList<>();
        ListTag a = t.getList("rumours", Tag.TAG_COMPOUND);
        for (int i = 0; i < a.size(); i++) {
            CompoundTag c = a.getCompound(i);
            l.add(new Rumour(Who.at(c.getInt("with")), c.getInt("day"), c.getString("what"), c.getInt("knows")));
        }
        return l;
    }

    private Gossip() {
    }
}
