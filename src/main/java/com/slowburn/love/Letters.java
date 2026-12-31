package com.slowburn.love;

import com.slowburn.person.Who;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Notes on the table, letters under the door, and fireworks. */
public final class Letters {
    /** Something they've written to you, by the name it has in their file. */
    public static void give(ServerPlayer p, Who w, String key) {
        String s = Script.own(w, "letter." + key);
        if (s == null) {
            return;
        }
        Bond b = Hearts.of(p).with(w);
        s = s.replace("{you}", p.getGameProfile().getName()).replace("{gift}", b.mem.getOrDefault("gift", "flowers")).replace("\\n", "\n");
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        CompoundTag t = book.getOrCreateTag();
        t.putString("title", key.startsWith("morning") ? "A note on the table" : "A letter from " + w.first());
        t.putString("author", w.first());
        ListTag pages = new ListTag();
        for (String page : s.split("\\|\\|")) {
            pages.add(StringTag.valueOf(Component.Serializer.toJson(Component.literal(page.trim()))));
        }
        t.put("pages", pages);
        if (!p.getInventory().add(book)) {
            p.drop(book, false);
        }
    }

    static ItemStack rocket(RandomSource r) {
        ItemStack s = new ItemStack(Items.FIREWORK_ROCKET);
        CompoundTag f = s.getOrCreateTagElement("Fireworks"), e = new CompoundTag();
        int[] c = { 0xFF7FA8, 0xFFD28A, 0xF4F0FF, 0xE23A5A, 0xC6B4F2, 0xFFB26B };
        e.putByte("Type", (byte) (r.nextInt(3) == 0 ? 1 : 0));
        e.putIntArray("Colors", new int[] { c[r.nextInt(6)], c[r.nextInt(6)] });
        e.putIntArray("FadeColors", new int[] { c[r.nextInt(6)] });
        e.putBoolean("Flicker", r.nextBoolean());
        e.putBoolean("Trail", r.nextBoolean());
        ListTag l = new ListTag();
        l.add(e);
        f.put("Explosions", l);
        f.putByte("Flight", (byte) (1 + r.nextInt(2)));
        return s;
    }

    private Letters() {
    }
}
