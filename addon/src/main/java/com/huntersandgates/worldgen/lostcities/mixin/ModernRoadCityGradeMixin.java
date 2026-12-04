package com.huntersandgates.worldgen.lostcities.mixin;

import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import com.huntersandgates.worldgen.lostcities.LostCitiesCompatibility;
import mcjty.lostcities.varia.ChunkCoord;
import mcjty.lostcities.worldgen.IDimensionInfo;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** New full-world policy alone pins buildings and streets to their common saved entrance grade. */
@Pseudo
@Mixin(targets = "mcjty.lostcities.worldgen.lost.BuildingInfo", remap = false)
public abstract class ModernRoadCityGradeMixin {
    @Inject(method = "computeCityLevel(Lmcjty/lostcities/varia/ChunkCoord;Lmcjty/lostcities/worldgen/IDimensionInfo;)I",
            at = @At("HEAD"), cancellable = true, require = 1)
    private static void huntersgates$useReservedStreetGrade(ChunkCoord coordinate, IDimensionInfo provider, CallbackInfoReturnable<Integer> callback) {
        if (!LostCitiesCompatibility.PROFILE.equals(provider.getProfile().getName()) || !Level.OVERWORLD.equals(coordinate.dimension())) return;
        var world = provider.getWorld(); if (world == null || !ModernWorldServer.enabled(world.getLevel())) return;
        var grade = RoadConstructionServer.cityLevelFor(world.getLevel(), coordinate.chunkX(), coordinate.chunkZ());
        if (grade.isPresent()) callback.setReturnValue(grade.getAsInt());
    }
}
