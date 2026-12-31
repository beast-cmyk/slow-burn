package com.slowburn.net;

import com.slowburn.SlowBurn;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** What the server tells the players, and what they answer. */
public final class Net {
    private static final String VERSION = "2";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(new ResourceLocation(SlowBurn.ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    public static void init() {
        CHANNEL.registerMessage(0, CueMsg.class, CueMsg::write, CueMsg::new, CueMsg::handle);
        CHANNEL.registerMessage(1, AskMsg.class, AskMsg::write, AskMsg::new, AskMsg::handle);
        CHANNEL.registerMessage(2, TextMsg.class, TextMsg::write, TextMsg::new, TextMsg::handle);
    }

    public static void to(ServerPlayer p, String what, CompoundTag data) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new CueMsg(what, data));
    }

    public static void to(ServerPlayer p, String what) {
        to(p, what, new CompoundTag());
    }

    /** To everybody who can see something, and to it as well if it's a player. */
    public static void around(Entity e, String what, CompoundTag data) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> e), new CueMsg(what, data));
    }

    private Net() {
    }
}
