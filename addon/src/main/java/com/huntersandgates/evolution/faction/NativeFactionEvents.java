package com.huntersandgates.evolution.faction;

import com.huntersandgates.HuntersGates;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Committed observations only. This listener never uncancels or manufactures damage or death. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class NativeFactionEvents {
    private NativeFactionEvents() {}
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void damaged(LivingDamageEvent.Post event) {
        if (ModList.get().isLoaded("hunter_society"))
            NativeFactionConflicts.committedDamage(event.getSource(), event.getEntity(), event.getNewDamage());
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void death(LivingDeathEvent event) {
        if (ModList.get().isLoaded("hunter_society")) NativeFactionConflicts.observeDeath(event.getSource(), event.getEntity());
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        if (ModList.get().isLoaded("hunter_society")) NativeFactionConflicts.tick(event.getServer());
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {
        if (ModList.get().isLoaded("hunter_society")) NativeFactionConflicts.clear(event.getServer());
    }
}
