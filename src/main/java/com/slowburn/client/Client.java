package com.slowburn.client;

import com.slowburn.Reg;
import com.slowburn.SlowBurn;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** What the player's own game has to be told once. */
@Mod.EventBusSubscriber(modid = SlowBurn.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class Client {
    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(Reg.PERSON.get(), FolkRenderer::new);
        e.registerEntityRenderer(Reg.PASSER.get(), PasserRenderer::new);
        e.registerEntityRenderer(Reg.CAR.get(), CarRenderer::new);
    }

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent e) {
        Keys.register(e);
    }

    @SubscribeEvent
    public static void reload(RegisterClientReloadListenersEvent e) {
        e.registerReloadListener((ResourceManagerReloadListener) Client::again);
    }

    private static void again(ResourceManager m) {
        Vox.forget();
        Locks.forget();
        Flesh.forget();
        Clip.forget();
    }

    private Client() {
    }
}
