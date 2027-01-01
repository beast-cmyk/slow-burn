package com.slowburn.net;

import com.slowburn.love.Hearts;
import com.slowburn.love.Talk;
import com.slowburn.person.Wear;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** A player does something: picks an answer, hurries somebody along, dances a step, gets dressed. */
public record AskMsg(int what, int value) {
    public static final int PICK = 0, NEXT = 1, STEP = 2, DRESS = 3, KISS = 4, LEAVE = 5, DIARY = 6, VIEW = 7, NOTICE = 8, TOUCH = 9, TAKE = 10, LOOSE = 11, TURN = 12, IDEA = 13;

    public AskMsg(FriendlyByteBuf b) {
        this(b.readByte(), b.readByte());
    }

    public void write(FriendlyByteBuf b) {
        b.writeByte(this.what);
        b.writeByte(this.value);
    }

    public void handle(Supplier<NetworkEvent.Context> c) {
        c.get().enqueueWork(() -> {
            ServerPlayer p = c.get().getSender();
            if (p != null) {
                take(p);
            }
        });
        c.get().setPacketHandled(true);
    }

    void take(ServerPlayer p) {
        switch (this.what) {
            case PICK -> Talk.pick(p, this.value);
            case IDEA -> Talk.idea(p, this.value);
            case NEXT -> Talk.hurry(p);
            case STEP -> Talk.step(p, this.value);
            case KISS -> Talk.kiss(p);
            case LEAVE -> Talk.away(p);
            case DRESS -> Hearts.of(p).dress(p, Wear.at(this.value));
            case DIARY -> Hearts.of(p).diary(p);
            case TOUCH -> Talk.touch(p, this.value);
            case TAKE -> Talk.take(p);
            case TURN -> Talk.turn(p, this.value);
            case LOOSE -> Talk.loose(p);
            case NOTICE -> Talk.notice(p, this.value);
            case VIEW -> com.slowburn.love.Duo.watches(p, this.value == 1);
            default -> {
            }
        }
    }
}
