package com.huntersandgates.monster;

import com.huntersandgates.HuntersGates;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Optional Society classes never occur in subscriber signatures. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class MonsterGateEvents {
    private MonsterGateEvents() {}
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void rejectRetiredSnapshot(EntityJoinLevelEvent event) {
        if (ModList.get().isLoaded("hunter_society") && NativeMonsterGateBridge.rejectStaleJoin(event.getEntity()))
            event.setCanceled(true);
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void joined(EntityJoinLevelEvent event) {
        if (!event.isCanceled() && ModList.get().isLoaded("hunter_society")) {
            if (NativeMonsterGateBridge.rejectStaleJoin(event.getEntity())) event.setCanceled(true);
            else NativeMonsterGateBridge.joined(event.getEntity());
        }
    }
    @SubscribeEvent
    public static void left(EntityLeaveLevelEvent event) {
        if (ModList.get().isLoaded("hunter_society")) NativeMonsterGateBridge.left(event.getEntity());
    }
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void died(LivingDeathEvent event) {
        if (ModList.get().isLoaded("hunter_society")) NativeMonsterGateBridge.deathPending(event);
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void tick(ServerTickEvent.Post event) {
        if (ModList.get().isLoaded("hunter_society")) {
            HunterRescueRequests.tick(event.getServer());
            NativeMonsterGateBridge.tick(event.getServer());
        }
    }
    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        if (ModList.get().isLoaded("hunter_society")) NativeMonsterGateBridge.stopped(event.getServer());
    }
}
