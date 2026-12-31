package com.slowburn.love;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** What there is between one player and one person. */
public class Bond {
    public enum State { STRANGER, FRIEND, CRUSH, DATING, ENGAGED, MARRIED, EX }

    /** Love takes days and stays; heat takes minutes and goes; trust is lost faster than it's won. */
    public int love, heat, trust, kisses, hurt;
    public State state = State.STRANGER;
    /** What's happened, what was said and on which day, and what they've remembered about you. */
    public final Set<String> flags = new HashSet<>();
    public final Map<String, Integer> said = new HashMap<>();
    public final Map<String, String> mem = new HashMap<>();
    public int talkDay = -1, talks, giftDay = -1, dateDay = -1, since = -1;

    public void love(int by) {
        this.love = Mth.clamp(this.love + by, 0, 1000);
        if (this.state == State.STRANGER && this.love >= 60) {
            this.state = State.FRIEND;
        }
        if (this.state == State.FRIEND && this.love >= 180) {
            this.state = State.CRUSH;
        }
    }

    public void heat(int by) {
        this.heat = Mth.clamp(this.heat + by, 0, 100);
    }

    public boolean together() {
        return this.state == State.DATING || this.state == State.ENGAGED || this.state == State.MARRIED;
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("love", this.love);
        t.putInt("heat", this.heat);
        t.putInt("trust", this.trust);
        t.putInt("kisses", this.kisses);
        t.putInt("hurt", this.hurt);
        t.putString("state", this.state.name());
        t.putIntArray("days", new int[] { this.talkDay, this.talks, this.giftDay, this.dateDay, this.since });
        ListTag f = new ListTag();
        this.flags.forEach(s -> f.add(StringTag.valueOf(s)));
        t.put("flags", f);
        CompoundTag s = new CompoundTag(), m = new CompoundTag();
        this.said.forEach(s::putInt);
        this.mem.forEach(m::putString);
        t.put("said", s);
        t.put("mem", m);
        return t;
    }

    static Bond load(CompoundTag t) {
        Bond b = new Bond();
        b.love = t.getInt("love");
        b.heat = t.getInt("heat");
        b.trust = t.getInt("trust");
        b.kisses = t.getInt("kisses");
        b.hurt = t.getInt("hurt");
        for (State s : State.values()) {
            if (s.name().equals(t.getString("state"))) {
                b.state = s;
            }
        }
        int[] d = t.getIntArray("days");
        if (d.length == 5) {
            b.talkDay = d[0];
            b.talks = d[1];
            b.giftDay = d[2];
            b.dateDay = d[3];
            b.since = d[4];
        }
        ListTag f = t.getList("flags", Tag.TAG_STRING);
        for (int i = 0; i < f.size(); i++) {
            b.flags.add(f.getString(i));
        }
        CompoundTag s = t.getCompound("said"), m = t.getCompound("mem");
        for (String k : s.getAllKeys()) {
            b.said.put(k, s.getInt(k));
        }
        for (String k : m.getAllKeys()) {
            b.mem.put(k, m.getString(k));
        }
        return b;
    }
}
