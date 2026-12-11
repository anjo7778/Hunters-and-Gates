package com.huntersandgates.city.infrastructure;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.waystones.Alpha1Waystones;
import com.huntersandgates.release.Alpha1Profile;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** The existing generated settlement selects a fresh spawn and owns only its hub binding receipt. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class AwakeningSettlementEvents {
    private AwakeningSettlementEvents() {}

    @SubscribeEvent public static void spawn(LevelEvent.CreateSpawnPosition event) {
        if(!Alpha1Profile.reducedRuntime()||!(event.getLevel() instanceof ServerLevel level)
                ||!Level.OVERWORLD.equals(level.dimension())||event.getSettings().isInitialized())return;
        var plan=InfrastructureServer.planFor(level).orElseThrow(()->new IllegalStateException("Alpha 1 needs an admitted settlement before selecting its initial spawn"));
        var hub=plan.facilities().stream().filter(f->f.kind()==FacilityKind.ASSOCIATION)
                .min(Comparator.comparingInt(InfrastructurePlan.Facility::countryId).thenComparingInt(InfrastructurePlan.Facility::cityId))
                .orElseThrow(()->new IllegalStateException("Alpha 1 has no admitted Association spawn"));
        // Level.Load has frozen the plans before NeoForge requests the first spawn.
        // Native spawn preparation subsequently generates this ordinary reserved area.
        // Keep vanilla's new-player random radius from selecting the adjacent roof.
        level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_SPAWN_RADIUS).set(0,level.getServer());
        event.getSettings().setSpawn(hub.entrance(),hub.facing().getOpposite().toYRot());
        event.setCanceled(true);
    }

    public static BlockPos hubPosition(InfrastructurePlan.Facility facility){
        return facility.entrance().offset(facility.facing().getAxis()==Direction.Axis.Z?-3:0,0,
                facility.facing().getAxis()==Direction.Axis.X?-3:0);
    }
    public static UUID hubOwner(InfrastructurePlan plan,InfrastructurePlan.Facility facility){
        return UUID.nameUUIDFromBytes(("huntersgates:alpha1-hub:"+plan.fingerprint()+":"+facility.id()).getBytes(StandardCharsets.UTF_8));
    }

    @SubscribeEvent public static void tick(LevelTickEvent.Post event){
        if(!Alpha1Profile.reducedRuntime()||!(event.getLevel() instanceof ServerLevel level)
                ||!Level.OVERWORLD.equals(level.dimension())||level.getGameTime()%20!=0)return;
        var saved=InfrastructureServer.checkpointFor(level).orElse(null);
        if(saved==null||!saved.awakening())return;
        // One candidate per second, bounded by the existing frozen facility list.
        var hubs=saved.plan().facilities().stream().filter(f->f.kind()==FacilityKind.ASSOCIATION).toList();
        if(hubs.isEmpty())return;
        var facility=hubs.get(Math.floorMod(level.getGameTime()/20,hubs.size()));
        var position=hubPosition(facility);
        if(!level.hasChunkAt(position)||!InfrastructureServer.isReady(level,facility.id()))return;
        Alpha1Waystones.ensureHub(level,facility.id(),position,hubOwner(saved.plan(),facility),
                saved.waystone(facility.id()).orElse(null),"Hunter Association · settlement "+(facility.cityId()+1))
                .ifPresent(id->saved.bindWaystone(facility.id(),id));
    }
}
