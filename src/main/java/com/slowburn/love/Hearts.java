package com.slowburn.love;

import com.slowburn.net.Net;
import com.slowburn.person.Wear;
import com.slowburn.person.Who;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Everybody's feelings about everybody, kept with the world. */
public class Hearts extends SavedData {
    /** One player's side of it. */
    public static final class Heart {
        private final EnumMap<Who, Bond> bonds = new EnumMap<>(Who.class);
        public Wear wear;
        /** Another player, if that's who it is. */
        public UUID partner;
        public boolean wed, letter;
        /** They've said that they aren't grown up: everybody is their friend, and nothing more. */
        public boolean young;
        public int day = -1;
        /** When they were last here, by a real clock. */
        public long seen;
        /** What's being said about them. */
        final java.util.List<Gossip.Rumour> rumours = new java.util.ArrayList<>();

        public Bond with(Who w) {
            Bond b = this.bonds.computeIfAbsent(w, k -> new Bond());
            b.only = this.young;
            return b;
        }

        /** They've come back, and it may have been days, out there. */
        public void back() {
            long now = System.currentTimeMillis();
            if (this.seen > 0 && now - this.seen > 3 * 86400000L) {
                this.bonds.values().forEach(b -> {
                    if (b.love >= 90) {
                        b.flags.add("gone");
                    }
                });
            }
            this.seen = now;
        }

        /** Everybody is a friend from now on, and nobody has to explain anything. */
        void befriend(ServerPlayer p) {
            this.young = true;
            this.rumours.clear();
            for (Who w : Who.values()) {
                Bond b = with(w);
                if (b.state == Bond.State.STRANGER) {
                    continue;
                }
                b.state = Bond.State.FRIEND;
                b.love = Math.min(b.love, 170);
                b.heat = b.kisses = b.hurt = 0;
                b.facts.clear();
                b.mem.remove("last");
                b.fact(Talk.day(p), "you and the player are good friends");
                com.slowburn.person.Person n = com.slowburn.world.Town.find(p.serverLevel(), w);
                if (n != null) {
                    n.live(null);
                    n.follow(null);
                }
            }
            of(p.server).setDirty();
        }

        /** The one this player is with, or null. */
        public Who own() {
            for (Who w : Who.values()) {
                if (with(w).together()) {
                    return w;
                }
            }
            return null;
        }

        public void dress(ServerPlayer p, Wear w) {
            boolean yours = false;
            for (Wear f : Wear.FOR_YOU) {
                yours |= f == w;
            }
            this.wear = yours ? w : null;
            of(p.server).setDirty();
            shown(p, p);
        }

        /** Tell somebody what this player has on. */
        public void shown(ServerPlayer p, ServerPlayer to) {
            CompoundTag t = new CompoundTag();
            t.putInt("who", p.getId());
            t.putInt("wear", this.wear == null ? -1 : this.wear.ordinal());
            if (to == p) {
                Net.around(p, "wear", t);
            } else {
                Net.to(to, "wear", t);
            }
        }

        public void diary(ServerPlayer p) {
            CompoundTag t = new CompoundTag();
            for (Who w : Who.values()) {
                Bond b = with(w);
                CompoundTag one = new CompoundTag();
                one.putInt("love", b.love);
                one.putInt("heat", b.heat);
                one.putInt("kisses", b.kisses);
                one.putInt("state", b.state.ordinal());
                one.putBoolean("met", b.talkDay >= 0);
                one.putString("note", Talk.note(w, b));
                t.put(w.id(), one);
            }
            t.putInt("wear", this.wear == null ? -1 : this.wear.ordinal());
            Net.to(p, "diary", t);
        }

        private CompoundTag save() {
            CompoundTag t = new CompoundTag();
            this.bonds.forEach((w, b) -> t.put(w.id(), b.save()));
            t.putInt("wear", this.wear == null ? -1 : this.wear.ordinal());
            t.putBoolean("wed", this.wed);
            t.putBoolean("letter", this.letter);
            t.putBoolean("young", this.young);
            t.putInt("day", this.day);
            t.putLong("seen", this.seen);
            t.put("rumours", Gossip.save(this.rumours));
            if (this.partner != null) {
                t.putUUID("partner", this.partner);
            }
            return t;
        }

        private static Heart load(CompoundTag t) {
            Heart h = new Heart();
            for (Who w : Who.values()) {
                if (t.contains(w.id(), Tag.TAG_COMPOUND)) {
                    h.bonds.put(w, Bond.load(t.getCompound(w.id())));
                }
            }
            h.wear = Wear.at(t.getInt("wear"));
            h.wed = t.getBoolean("wed");
            h.letter = t.getBoolean("letter");
            h.young = t.getBoolean("young");
            h.day = t.getInt("day");
            h.seen = t.getLong("seen");
            h.rumours.addAll(Gossip.load(t));
            h.partner = t.hasUUID("partner") ? t.getUUID("partner") : null;
            return h;
        }
    }

    private final Map<UUID, Heart> all = new HashMap<>();

    public static Hearts of(MinecraftServer s) {
        return s.overworld().getDataStorage().computeIfAbsent(Hearts::load, Hearts::new, "slowburn_hearts");
    }

    public static Heart of(ServerPlayer p) {
        Hearts h = of(p.server);
        h.setDirty();
        return h.all.computeIfAbsent(p.getUUID(), k -> new Heart());
    }

    /** Whether somebody else is already with this person. */
    public UUID taken(Who w, UUID but) {
        for (Map.Entry<UUID, Heart> e : this.all.entrySet()) {
            if (!e.getKey().equals(but) && e.getValue().with(w).together()) {
                return e.getKey();
            }
        }
        return null;
    }

    /** Who this person is married to, or null. */
    public UUID wedTo(Who w) {
        for (Map.Entry<UUID, Heart> e : this.all.entrySet()) {
            if (e.getValue().with(w).state == Bond.State.MARRIED) {
                return e.getKey();
            }
        }
        return null;
    }

    static Hearts load(CompoundTag t) {
        Hearts h = new Hearts();
        for (String k : t.getAllKeys()) {
            try {
                h.all.put(UUID.fromString(k), Heart.load(t.getCompound(k)));
            } catch (IllegalArgumentException e) {
                com.slowburn.SlowBurn.LOG.warn("Nobody is called {}", k);
            }
        }
        return h;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        this.all.forEach((k, v) -> t.put(k.toString(), v.save()));
        return t;
    }
}
