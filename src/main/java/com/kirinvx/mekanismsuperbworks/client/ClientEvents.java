package com.kirinvx.mekanismsuperbworks.client;

import com.kirinvx.mekanismsuperbworks.MekanismSuperbWorks;
import com.kirinvx.mekanismsuperbworks.registry.ModRegistry;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = MekanismSuperbWorks.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientEvents {
    private ClientEvents() {
    }

    @SubscribeEvent
    public static void registerScreens(FMLClientSetupEvent event) {
        event.enqueueWork(() -> MenuScreens.register(
                ModRegistry.ASSEMBLY_TABLE_CONTAINER.get(), AssemblyTableScreen::new));
    }
}
