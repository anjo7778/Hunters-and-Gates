package com.huntersandgates.transport.aircraft;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.transport.service.PrivateAircraftService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Native entities retain normal chunk lifetime. No aircraft or chunk is
 * spawned merely because a private registration exists offscreen. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class PrivateAircraftEvents {
    private PrivateAircraftEvents() {}
    // This subscriber is loaded in every runtime. Resolve the optional service
    // only after checking both mods here: loading its class to call enabled()
    // already links the native PlaneEntity signatures when the engine is absent.
    private static boolean enabled() { return ModList.get().isLoaded("simpleplanes") && ModList.get().isLoaded("hunter_society"); }
    @SubscribeEvent public static void join(EntityJoinLevelEvent event) {
        if (enabled() && event.getLevel() instanceof ServerLevel level
                && !PrivateAircraftService.joined(level, event.getEntity())) event.setCanceled(true);
    }
    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event) {
        if (enabled() && event.getLevel() instanceof ServerLevel level) PrivateAircraftService.left(level, event.getEntity());
    }
    @SubscribeEvent public static void mount(EntityMountEvent event) {
        if (enabled() && event.isMounting() && event.getEntityBeingMounted().level() instanceof ServerLevel
                && !PrivateAircraftService.mayMount(event.getEntityMounting(), event.getEntityBeingMounted())) event.setCanceled(true);
    }
    @SubscribeEvent public static void interact(PlayerInteractEvent.EntityInteract event) {
        if (enabled() && event.getEntity() instanceof ServerPlayer player && !PrivateAircraftService.mayInteract(player, event.getTarget())) {
            event.setCanceled(true); event.setCancellationResult(InteractionResult.FAIL);
        }
    }
    @SubscribeEvent public static void interactSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        if (enabled() && event.getEntity() instanceof ServerPlayer player && !PrivateAircraftService.mayInteract(player, event.getTarget())) {
            event.setCanceled(true); event.setCancellationResult(InteractionResult.FAIL);
        }
    }
    @SubscribeEvent public static void attack(AttackEntityEvent event) {
        if (enabled() && event.getEntity() instanceof ServerPlayer player && !PrivateAircraftService.mayInteract(player, event.getTarget())) event.setCanceled(true);
    }
}
