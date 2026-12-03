package com.huntersandgates.society;

import com.huntersandgates.HuntersGates;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** No native optional class appears in this subscriber's signatures. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class SocietyBridgeEvents {
    private SocietyBridgeEvents() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void started(ServerStartedEvent event) {
        if (ModList.get().isLoaded("hunter_society")) NativeSocietyGrowthBridge.start(event.getServer());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void tick(ServerTickEvent.Post event) {
        if (ModList.get().isLoaded("hunter_society")) {
            NativeSocietyGrowthBridge.tick(event.getServer());
            SocietyServices.tick(event.getServer());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void joined(EntityJoinLevelEvent event) {
        if (!event.isCanceled() && ModList.get().isLoaded("hunter_society"))
            com.huntersandgates.society.raid.NativeRaidPresence.observe(event.getEntity());
    }

    @SubscribeEvent
    public static void left(EntityLeaveLevelEvent event) {
        if (ModList.get().isLoaded("hunter_society"))
            com.huntersandgates.society.raid.NativeRaidPresence.observe(event.getEntity());
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        if (ModList.get().isLoaded("hunter_society")) NativeSocietyGrowthBridge.reset();
    }
}
