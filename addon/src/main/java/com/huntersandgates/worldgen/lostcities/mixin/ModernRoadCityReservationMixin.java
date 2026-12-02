package com.huntersandgates.worldgen.lostcities.mixin;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import com.huntersandgates.worldgen.lostcities.LostCitiesCompatibility;
import mcjty.lostcities.config.LostCityProfile;
import mcjty.lostcities.varia.ChunkCoord;
import mcjty.lostcities.worldgen.IDimensionInfo;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** This pre-spawn reservation applies before native single/multibuilding selection, never as a retrofit. */
@Pseudo
@Mixin(targets = "mcjty.lostcities.worldgen.lost.City", remap = false, priority = 1100)
public abstract class ModernRoadCityReservationMixin {
    @Inject(method = "getCityFactor(Lmcjty/lostcities/varia/ChunkCoord;Lmcjty/lostcities/worldgen/IDimensionInfo;Lmcjty/lostcities/config/LostCityProfile;)F",
            at = @At("HEAD"), cancellable = true, require = 1, order = 900)
    private static void huntersgates$reserveFreshRoadAndFacilityChunks(ChunkCoord coordinate, IDimensionInfo provider,
                                                                     LostCityProfile profile, CallbackInfoReturnable<Float> callback) {
        if (!LostCitiesCompatibility.PROFILE.equals(profile.getName()) || !Level.OVERWORLD.equals(coordinate.dimension())) return;
        var world = provider.getWorld(); if (world == null || !ModernWorldServer.enabled(world.getLevel())) return;
        var level = world.getLevel();
        if (RoadConstructionServer.planFor(level).filter(p -> p.reservesChunk(coordinate.chunkX(), coordinate.chunkZ())).isPresent()
                || InfrastructureServer.planFor(level).filter(p -> p.reservesChunk(coordinate.chunkX(), coordinate.chunkZ())).isPresent()
                || net.neoforged.fml.ModList.get().isLoaded("mtr")
                    && com.huntersandgates.transport.service.RailInfrastructureServer.reservesChunk(level, coordinate.chunkX(), coordinate.chunkZ()))
            callback.setReturnValue(0F);
    }
}
