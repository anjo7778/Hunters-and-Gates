package com.huntersandgates.society;

import com.huntersandgates.HuntersGates;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** No native optional class appears in this subscriber's signatures. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class SocietyBridgeEvents {
    private SocietyBridgeEvents() {}

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        if (ModList.get().isLoaded("hunter_society")) com.huntersandgates.society.life.CivilAgingServer.register(event.getDispatcher());
        if (ModList.get().isLoaded("hunter_society")) com.huntersandgates.society.life.HunterPhysiologyServer.register(event.getDispatcher());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void started(ServerStartedEvent event) {
        if (ModList.get().isLoaded("hunter_society")) NativeSocietyGrowthBridge.start(event.getServer());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void tick(ServerTickEvent.Post event) {
        if (ModList.get().isLoaded("hunter_society")) {
            NativeSocietyGrowthBridge.tick(event.getServer());
            com.huntersandgates.society.life.CivilAgingServer.tick(event.getServer());
            SocietyServices.tick(event.getServer());
            com.huntersandgates.immersion.NativeNpcMiningAdmission.tick(event.getServer());
        }
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        if (ModList.get().isLoaded("hunter_society")) {
            NativeSocietyGrowthBridge.reset();
            com.huntersandgates.immersion.NativeNpcMiningAdmission.stopped(event.getServer());
        }
    }
}
