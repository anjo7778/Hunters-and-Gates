package com.huntersandgates.transport.service;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.IntegrationPerformance;
import com.huntersandgates.integration.IntegrationTickMetrics.Domain;
import com.huntersandgates.transport.vehicle.RoadTrafficServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Optional engines are touched only after their runtime guards; old worlds remain unchanged. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class TransportEvents {
    private TransportEvents() {}
    private static boolean enabled() { return ModList.get().isLoaded("automobility") && ModList.get().isLoaded("hunter_society"); }
    @SubscribeEvent public static void starting(ServerAboutToStartEvent event) { if (ModList.get().isLoaded("mtr")) MtrNativeAdapter.configure(event.getServer()); }
    @SubscribeEvent public static void tick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension().equals(Level.OVERWORLD)) {
            var server = level.getServer();
            IntegrationPerformance.measure(server, Domain.ROAD_FURNITURE,
                    () -> com.huntersandgates.transport.roads.RoadFurnitureServer.tick(level));
            if (enabled()) {
                IntegrationPerformance.measure(server, Domain.ROAD_TRAFFIC, () -> RoadTrafficServer.tick(level));
                IntegrationPerformance.measure(server, Domain.VEHICLE_RECOVERY, () -> VehicleRecoveryService.tick(level));
            }
            if (ModList.get().isLoaded("mtr")) {
                IntegrationPerformance.measure(server, Domain.NATIVE_NETWORK, () -> RailInfrastructureServer.tick(level));
                IntegrationPerformance.measure(server, Domain.NATIVE_JOURNEYS, () -> MtrJourneyServer.tick(level));
            }
        }
    }
    @SubscribeEvent public static void join(EntityJoinLevelEvent event) {
        if (enabled() && event.getLevel() instanceof ServerLevel level && !RoadTrafficServer.joined(level, event.getEntity())) event.setCanceled(true);
    }
    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event) {
        if (enabled() && event.getLevel() instanceof ServerLevel level) RoadTrafficServer.left(level, event.getEntity());
    }
    @SubscribeEvent public static void mount(EntityMountEvent event) {
        if (enabled() && event.isMounting() && event.getEntityBeingMounted().level() instanceof ServerLevel
                && !RoadTrafficServer.mayMount(event.getEntityMounting(), event.getEntityBeingMounted())) event.setCanceled(true);
    }
    @SubscribeEvent public static void interact(PlayerInteractEvent.EntityInteract event) {
        if (enabled() && event.getEntity() instanceof ServerPlayer player && !RoadTrafficServer.mayInteract(player, event.getTarget())) {
            event.setCanceled(true); event.setCancellationResult(InteractionResult.FAIL);
        }
    }
    @SubscribeEvent public static void interactSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        if (enabled() && event.getEntity() instanceof ServerPlayer player && !RoadTrafficServer.mayInteract(player, event.getTarget())) {
            event.setCanceled(true); event.setCancellationResult(InteractionResult.FAIL);
        }
    }
    @SubscribeEvent public static void attack(AttackEntityEvent event) {
        if (enabled() && event.getEntity() instanceof ServerPlayer player && !RoadTrafficServer.mayInteract(player, event.getTarget())) event.setCanceled(true);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {
        TransportService.stopped(event.getServer()); if (ModList.get().isLoaded("mtr")) { MtrJourneyServer.stopped(event.getServer()); RailInfrastructureServer.stopped(event.getServer()); } if (enabled()) RoadTrafficServer.stopped(event.getServer());
    }
}
