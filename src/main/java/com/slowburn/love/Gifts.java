package com.slowburn.love;

import com.slowburn.Reg;
import com.slowburn.person.Mood;
import com.slowburn.person.Who;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;

import java.util.Map;

/** What people like to be given, and what they say about it. */
final class Gifts {
    private static final Map<Who, String> LOVES = Map.of(Who.MIRA, "honey_bottle sweet_berries glow_berries vanilla cocoa_beans honeycomb", Who.CASS, "book writable_book clock spyglass black_dye ink_sac", Who.JUNO, "music_disc note_block goat_horn amethyst_shard peony rose_bush",
            Who.THEO, "nautilus_shell cod salmon tropical_fish pufferfish fishing_rod heart_of_the_sea", Who.ISLA, "lily_of_the_valley azure_bluet tea golden_apple glistering_melon_slice snowball", Who.RAF, "gold_ingot gold_nugget emerald ender_pearl diamond name_tag",
            Who.WREN, "amethyst_shard echo_shard feather glow_ink_sac end_rod nautilus_shell", Who.DEV, "iron_ingot copper_ingot coal lava_bucket netherite_scrap blaze_rod", Who.NADIA, "bow arrow lantern shield cookie golden_carrot", Who.OREN, "book paper map compass writable_book feather");
    private static final String HATES = "rotten_flesh poisonous_potato spider_eye bone dead_bush gunpowder slime_ball dirt cobblestone";

    static String id(ItemStack s) {
        return BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
    }

    static boolean good(ItemStack s) {
        return !s.is(Reg.LETTER.get()) && !s.is(Reg.RING.get());
    }

    static String called(ItemStack s) {
        return (s.getCount() > 1 ? "one " : "the ") + s.getHoverName().getString().toLowerCase(java.util.Locale.ROOT);
    }

    static void give(Talk t, ItemStack s) {
        Bond b = t.bond();
        int today = Talk.day(t.you);
        if (b.giftDay == today) {
            t.speak("@gift.again");
            t.then("nothing");
            return;
        }
        b.giftDay = today;
        String id = id(s);
        boolean loved = false;
        for (String l : LOVES.get(t.who).split(" ")) {
            loved |= id.equals(l) || id.startsWith(l + "_") && l.length() > 6;
        }
        boolean flowers = s.is(ItemTags.FLOWERS) || s.is(Reg.BOUQUET.get()), sweet = s.is(Reg.CHOCOLATES.get()) || s.isEdible();
        String how;
        if (loved) {
            how = "loved";
            t.love(26);
            b.heat(12);
            t.them.feel(Mood.FLUSTERED);
        } else if ((" " + HATES + " ").contains(" " + id + " ")) {
            how = "hated";
            t.love(-8);
            t.them.feel(Mood.CROSS);
        } else if (s.is(Reg.BOUQUET.get()) || s.is(Reg.CHOCOLATES.get())) {
            how = s.is(Reg.BOUQUET.get()) ? "flowers" : "sweets";
            t.love(18);
            b.heat(10);
            t.them.feel(Mood.SHY);
        } else if (flowers) {
            how = "flowers";
            t.love(12);
            b.heat(6);
            t.them.feel(Mood.SHY);
        } else {
            how = sweet ? "sweets" : "fine";
            t.love(sweet ? 9 : 5);
            t.them.feel(Mood.WARM);
        }
        b.fact(today, "the player gave you " + s.getHoverName().getString().toLowerCase(java.util.Locale.ROOT) + (loved ? ", and it was exactly what you'd have chosen" : how.equals("hated") ? ", and you had no idea what to do with it" : ", and you liked it"));
        b.mem.put("gift", s.getHoverName().getString().toLowerCase(java.util.Locale.ROOT));
        s.shrink(1);
        t.speak("@gift." + how);
        t.then("nothing");
    }

    private Gifts() {
    }
}
