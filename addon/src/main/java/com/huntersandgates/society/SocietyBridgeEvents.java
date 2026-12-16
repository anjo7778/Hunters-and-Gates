package com.huntersandgates.society;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.citylife.ReviewedDistrictStartup;
import com.huntersandgates.integration.IntegrationPerformance;
import com.huntersandgates.integration.IntegrationTickMetrics.Domain;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** No native optional class appears in this subscriber's signatures. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class SocietyBridgeEvents {
    private SocietyBridgeEvents() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void started(ServerStartedEvent event) {
        if (ModList.get().isLoaded("hunter_society")) {
            NativeSocietyGrowthBridge.start(event.getServer());
            ReviewedDistrictStartup.start(event.getServer());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void tick(ServerTickEvent.Post event) {
        if (ModList.get().isLoaded("hunter_society")) {
            IntegrationPerformance.measure(event.getServer(), Domain.SOCIETY_GROWTH,
                    () -> NativeSocietyGrowthBridge.tick(event.getServer()));
            SocietyServices.tick(event.getServer());
            ReviewedDistrictStartup.tick(event.getServer());
        }
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        ReviewedDistrictStartup.stop(event.getServer());
        if (ModList.get().isLoaded("hunter_society")) {
            NativeSocietyGrowthBridge.reset();
            SocietyServices.stopPublication(event.getServer());
        }
    }
}
