package com.slowburn.world;

import com.slowburn.Reg;
import com.slowburn.net.Net;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** The letter that it all begins with. Reading it takes you to Lantern Bay. */
public class LetterItem extends Item {
    public LetterItem(Properties p) {
        super(p);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack s = p.getItemInHand(hand);
        if (p instanceof ServerPlayer sp) {
            read(sp);
        }
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }

    private static void read(ServerPlayer p) {
        p.playNotifySound(Reg.PAGE.get(), SoundSource.PLAYERS, 1, 1);
        for (int i = 1; i <= 6; i++) {
            p.sendSystemMessage(Component.translatable("slowburn.letter." + i, p.getGameProfile().getName()).withStyle(Style.EMPTY.withColor(i == 6 ? 0xE8A9BE : 0xF1E3CC).withItalic(true)));
        }
        p.sendSystemMessage(Component.translatable("slowburn.letter.go").withStyle(Style.EMPTY.withColor(0xFFD28A).withBold(true).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/slowburn go"))));
    }

    /** Off to the town, which is built if it isn't there yet. */
    public static void go(ServerPlayer p) {
        ServerLevel over = p.server.overworld();
        Town t = Town.of(over);
        if (p.level() != over) {
            p.sendSystemMessage(Component.translatable("slowburn.elsewhere").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (t.middle == null) {
            t.begin(over, p);
            return;
        }
        if (!t.built) {
            return;
        }
        Vec3 a = t.at("doorstep", null);
        net.minecraft.nbt.CompoundTag f = new net.minecraft.nbt.CompoundTag();
        f.putString("say", "Lantern Bay");
        Net.to(p, "fade", f);
        p.teleportTo(over, a.x, a.y, a.z, t.yaw("doorstep"), 0);
        p.sendSystemMessage(Component.translatable("slowburn.arrive").withStyle(Style.EMPTY.withColor(0xE8A9BE).withItalic(true)));
    }

    @Override
    public void appendHoverText(ItemStack s, Level level, List<Component> to, TooltipFlag f) {
        to.add(Component.translatable("item.slowburn.letter.about").withStyle(ChatFormatting.GRAY));
    }
}
