package com.slowburn.net;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Something for a player's screen to show: what, and whatever goes with it. */
public record CueMsg(String what, CompoundTag data) {
    public CueMsg(FriendlyByteBuf b) {
        this(b.readUtf(), b.readNbt());
    }

    public void write(FriendlyByteBuf b) {
        b.writeUtf(this.what);
        b.writeNbt(this.data);
    }

    public void handle(Supplier<NetworkEvent.Context> c) {
        c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.slowburn.client.Cues.play(this.what, this.data)));
        c.get().setPacketHandled(true);
    }
}
