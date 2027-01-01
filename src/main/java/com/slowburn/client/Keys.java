package com.slowburn.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.slowburn.SlowBurn;
import com.slowburn.net.AskMsg;
import com.slowburn.net.Net;
import com.slowburn.net.TextMsg;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientChatEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/** The keys, and what the game does here every tick. */
@Mod.EventBusSubscriber(modid = SlowBurn.ID, value = Dist.CLIENT)
public final class Keys {
    static final KeyMapping DIARY = new KeyMapping("key.slowburn.diary", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, "key.categories.slowburn");

    static void register(RegisterKeyMappingsEvent e) {
        e.register(DIARY);
    }

    static void ask(int what, int value) {
        Net.CHANNEL.sendToServer(new AskMsg(what, value));
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        if (e.phase == TickEvent.Phase.START) {
            // the key that changes the view does it here too
            while (Stage.on() && mc.options.keyTogglePerspective.consumeClick()) {
                Stage.flip();
                ask(AskMsg.VIEW, Stage.inside ? 0 : 1);
                view(true);
                Hud.note(Component.translatable(Stage.inside ? "slowburn.view.in" : "slowburn.view.out"));
            }
            // and the key for the chat is for talking to whoever's in front of you
            while ((Hud.turn || Hud.answers > 0) && Hud.talking && mc.screen == null && turn != null && mc.options.keyChat.consumeClick()) {
                say();
            }
            // while there's something to answer, the number keys are for that
            if (Hud.answers > 0 && mc.screen == null) {
                for (int i = 0; i < mc.options.keyHotbarSlots.length; i++) {
                    while (mc.options.keyHotbarSlots[i].consumeClick()) {
                        if (i < Hud.answers) {
                            Hud.answers = 0;
                            ask(AskMsg.PICK, i + 1);
                        }
                    }
                }
            }
            return;
        }
        if (since >= 0 && ++since > 40) {
            since = -1;
            Ai.tell();
            ask(AskMsg.VIEW, Stage.inside ? 0 : 1);
        }
        Ai.tick();
        Wall.watch(mc);
        while (DIARY.consumeClick()) {
            if (mc.screen == null) {
                ask(AskMsg.DIARY, 0);
            }
        }
        if (!mc.isPaused()) {
            Stage.tick();
            Hud.tick();
        }
    }

    @SubscribeEvent
    public static void key(InputEvent.Key e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || e.getAction() != GLFW.GLFW_PRESS) {
            return;
        }
        int k = e.getKey();
        if (Hud.dancing) {
            int d = k == GLFW.GLFW_KEY_W || k == GLFW.GLFW_KEY_UP ? 0 : k == GLFW.GLFW_KEY_D || k == GLFW.GLFW_KEY_RIGHT ? 1 : k == GLFW.GLFW_KEY_S || k == GLFW.GLFW_KEY_DOWN ? 2 : k == GLFW.GLFW_KEY_A || k == GLFW.GLFW_KEY_LEFT ? 3 : -1;
            if (d >= 0) {
                ask(AskMsg.STEP, d);
            }
        } else if (k == GLFW.GLFW_KEY_SPACE) {
            if (Hud.isNear()) {
                ask(AskMsg.KISS, 0);
            } else if (Stage.on() || Hud.answers == 0) {
                ask(AskMsg.NEXT, 0);
            }
        }
        if (k == GLFW.GLFW_KEY_H && leads()) {
            Lead.help();
        }
        if (k == GLFW.GLFW_KEY_G && leads()) {
            Lead.change();
        }
        if (Stage.on() && k == GLFW.GLFW_KEY_BACKSPACE) {
            ask(AskMsg.LEAVE, 0);
        }
    }

    /** Hands are for holding, just now. */
    @SubscribeEvent
    public static void click(InputEvent.InteractionKeyMappingTriggered e) {
        if (Stage.on()) {
            e.setSwingHand(false);
            e.setCanceled(true);
            Stage.Scene s = Stage.mine();
            if (e.isAttack() && Hud.isNear() && Hud.ripe()) {
                ask(AskMsg.KISS, 0);
            } else if (e.isAttack() && s != null && s.lead == null && s.age > 24 && Stage.kiss(s) && !s.name.equals("kiss.forehead")) {
                // it can be yours from here
                ask(AskMsg.TAKE, 0);
            }
        }
    }

    static boolean leads() {
        Stage.Scene s = Stage.on() ? Stage.mine() : null;
        return s != null && s.lead != null;
    }

    private static int pushing;

    /** Feet stay where they are, while somebody's got hold of you: those keys are for something else. */
    @SubscribeEvent
    public static void feet(net.minecraftforge.client.event.MovementInputUpdateEvent e) {
        if (Stage.on()) {
            net.minecraft.client.player.Input i = e.getInput();
            // unless it's your turn, and what you'd like to do is walk
            boolean mine = (Hud.turn || Hud.answers > 0) && !leads() && !Hud.isNear() && !Hud.dancing;
            pushing = mine && (i.up || i.down || i.left || i.right) ? pushing + 1 : 0;
            if (pushing == 8) {
                ask(AskMsg.LOOSE, 0);
            }
            i.forwardImpulse = i.leftImpulse = 0;
            i.up = i.down = i.left = i.right = i.jumping = i.shiftKeyDown = false;
        }
    }

    /** It's your turn to say something, and you can start typing straight away. */
    static void turn(net.minecraft.nbt.CompoundTag t) {
        Minecraft mc = Minecraft.getInstance();
        Hud.answers = 0;
        Hud.turn = true;
        turn = t;
        if (Ai.open) {
            say();
        } else {
            Hud.note(Component.translatable("slowburn.turn", mc.options.keyChat.getTranslatedKeyMessage()));
        }
    }

    private static net.minecraft.nbt.CompoundTag turn;

    /** There are answers to pick from; or you say something of your own. */
    static void ask(net.minecraft.nbt.CompoundTag t) {
        turn = t.contains("who") ? t : null;
        if (turn != null) {
            hint();
        }
    }

    private static void say() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen == null && turn != null) {
            java.util.List<String> l = new java.util.ArrayList<>();
            net.minecraft.nbt.ListTag all = turn.getList("ideas", net.minecraft.nbt.Tag.TAG_STRING);
            for (int i = 0; i < all.size(); i++) {
                l.add(all.getString(i));
            }
            mc.setScreen(new SayScreen(turn.getString("who"), turn.getInt("colour"), turn.getString("last"), turn.getBoolean("pass"), l, turn.getBoolean("show")));
        }
    }

    private static int told;

    /** Say, the first times, that it can be seen from outside as well. */
    static void outside() {
        Minecraft mc = Minecraft.getInstance();
        if (told < 2) {
            told++;
            Hud.note(Component.translatable("slowburn.view", mc.options.keyTogglePerspective.getTranslatedKeyMessage()));
        }
    }

    /** Remember, or be reminded, which way they like to see it. */
    private static void view(boolean save) {
        java.nio.file.Path f = net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get().resolve("slowburn-view.txt");
        try {
            if (save) {
                java.nio.file.Files.writeString(f, Stage.inside ? "first person" : "outside");
            } else if (java.nio.file.Files.exists(f)) {
                Stage.inside = !java.nio.file.Files.readString(f).trim().equals("outside");
            }
        } catch (java.io.IOException e) {
            SlowBurn.LOG.warn("Couldn't keep slowburn-view.txt");
        }
    }

    private static int since = -1;
    private static boolean hinted;

    /** What's typed while you're talking to somebody is for them, and nobody else hears it. */
    @SubscribeEvent
    public static void chat(ClientChatEvent e) {
        if (!Hud.talking || e.getMessage().startsWith("/")) {
            return;
        }
        e.setCanceled(true);
        Minecraft.getInstance().gui.getChat().addRecentChat(e.getMessage());
        Net.CHANNEL.sendToServer(new TextMsg(TextMsg.SAID, 0, e.getMessage()));
    }

    /** Once, that there's more to say than what's on the list. */
    static void hint() {
        if (!hinted && !Ai.ready()) {
            hinted = true;
            Minecraft mc = Minecraft.getInstance();
            mc.gui.getChat().addMessage(Component.translatable("slowburn.noai", mc.options.keyChat.getTranslatedKeyMessage(), DIARY.getTranslatedKeyMessage()).withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    }

    @SubscribeEvent
    public static void in(ClientPlayerNetworkEvent.LoggingIn e) {
        since = 0;
        view(false);
        Wall.arrive();
    }

    @SubscribeEvent
    public static void out(ClientPlayerNetworkEvent.LoggingOut e) {
        Stage.forget();
        Hud.forget();
        Tunes.forget();
        You.forget();
        Live.forget();
        Wall.forget();
    }

    private Keys() {
    }
}
