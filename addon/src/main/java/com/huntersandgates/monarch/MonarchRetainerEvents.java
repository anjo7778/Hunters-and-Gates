package com.huntersandgates.monarch;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.society.NativeSocietyShadowRetainers;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Optional Society types never occur in subscriber signatures or stored fields. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class MonarchRetainerEvents {
    private MonarchRetainerEvents() {}
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void target(LivingChangeTargetEvent event) {
        if (MonarchRetainers.protectsOwnedShadow(event.getEntity(), event.getNewAboutToBeSetTarget()))
            event.setCanceled(true);
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void ownDamage(LivingIncomingDamageEvent event) {
        if (MonarchRetainers.protectsOwnedShadow(event.getSource().getEntity(), event.getEntity()))
            event.setCanceled(true);
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void beforeDamage(LivingDamageEvent.Pre event) {
        if (ModList.get().isLoaded("hunter_society")) NativeSocietyShadowRetainers.beforeDamage(event);
    }
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void death(LivingDeathEvent event) {
        if (ModList.get().isLoaded("hunter_society")) NativeSocietyShadowRetainers.deathPending(event);
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void tick(ServerTickEvent.Post event) {
        if (ModList.get().isLoaded("hunter_society")) NativeSocietyShadowRetainers.tick(event.getServer());
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {
        if (ModList.get().isLoaded("hunter_society")) NativeSocietyShadowRetainers.stopped(event.getServer());
        MonarchRetainers.stopped(event.getServer());
    }
}
