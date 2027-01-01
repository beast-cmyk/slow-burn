package com.slowburn.net;

import com.slowburn.love.Mind;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Words from a player's own game: something they've typed, an answer their AI has written, or whether they have one at all. */
public record TextMsg(int what, int id, String text) {
    public static final int SAID = 0, ANSWER = 1, FAILED = 2, HAVE = 3, TRIAL = 4;
    private static final int MOST = 4000;

    public TextMsg(FriendlyByteBuf b) {
        this(b.readByte(), b.readInt(), b.readUtf(MOST));
    }

    public void write(FriendlyByteBuf b) {
        b.writeByte(this.what);
        b.writeInt(this.id);
        b.writeUtf(this.text.length() > MOST ? this.text.substring(0, MOST) : this.text, MOST);
    }

    public void handle(Supplier<NetworkEvent.Context> c) {
        c.get().enqueueWork(() -> {
            ServerPlayer p = c.get().getSender();
            if (p != null) {
                Mind.hear(p, this);
            }
        });
        c.get().setPacketHandled(true);
    }
}
