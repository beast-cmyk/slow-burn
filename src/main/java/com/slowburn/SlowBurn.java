package com.slowburn;

import com.mojang.logging.LogUtils;
import com.slowburn.net.Net;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/** Slow Burn: a small town by the sea, ten people in it, and however long it takes. */
@Mod(SlowBurn.ID)
public class SlowBurn {
    public static final String ID = "slowburn";
    public static final Logger LOG = LogUtils.getLogger();

    public SlowBurn() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        Reg.init(bus);
        Net.init();
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Conf.SPEC);
    }
}
