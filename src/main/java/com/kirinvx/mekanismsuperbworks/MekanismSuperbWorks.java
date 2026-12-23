package com.kirinvx.mekanismsuperbworks;

import com.kirinvx.mekanismsuperbworks.config.ConfigManager;
import com.kirinvx.mekanismsuperbworks.network.ModNetwork;
import com.kirinvx.mekanismsuperbworks.registry.ModRegistry;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(MekanismSuperbWorks.MOD_ID)
public final class MekanismSuperbWorks {
    public static final String MOD_ID = ModRegistry.MOD_ID;
    public static final Logger LOGGER = LoggerFactory.getLogger("mekanism_superb_works");

    public MekanismSuperbWorks(FMLJavaModLoadingContext context) {
        IEventBus modBus = context.getModEventBus();
        ModRegistry.register(modBus);
        ModNetwork.register();
        modBus.addListener(this::commonSetup);
        MinecraftForge.EVENT_BUS.register(com.kirinvx.mekanismsuperbworks.event.ModEvents.class);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(ConfigManager::load);
        LOGGER.info("Mekanism: Superb Works common setup complete");
    }
}
