package com.slowburn.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.slowburn.SlowBurn;
import com.slowburn.net.AskMsg;
import com.slowburn.net.Net;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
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
        if (Stage.on() && !Hud.isNear() && k == GLFW.GLFW_KEY_BACKSPACE) {
            ask(AskMsg.LEAVE, 0);
        }
    }

    /** Hands are for holding, just now. */
    @SubscribeEvent
    public static void click(InputEvent.InteractionKeyMappingTriggered e) {
        if (Stage.on()) {
            e.setSwingHand(false);
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void out(ClientPlayerNetworkEvent.LoggingOut e) {
        Stage.forget();
        Hud.forget();
        Tunes.forget();
        You.forget();
    }

    private Keys() {
    }
}
