package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.CityAuditNativeGenerationRecorder;
import mcjty.lostcities.varia.ChunkCoord;
import mcjty.lostcities.worldgen.IDimensionInfo;
import mcjty.lostcities.worldgen.lost.BuildingInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Observes the one original result without a second planner query or replacement. */
@Pseudo
@Mixin(targets = "mcjty.lostcities.worldgen.LostCityTerrainFeature", remap = false)
public abstract class NativeCityGenerationMixin {
    @Redirect(method = "generate(Lnet/minecraft/server/level/WorldGenRegion;Lnet/minecraft/world/level/chunk/ChunkAccess;)V",
            at = @At(value = "INVOKE", target = "Lmcjty/lostcities/worldgen/lost/BuildingInfo;getBuildingInfo(Lmcjty/lostcities/varia/ChunkCoord;Lmcjty/lostcities/worldgen/IDimensionInfo;)Lmcjty/lostcities/worldgen/lost/BuildingInfo;"),
            require = 1, allow = 1)
    private BuildingInfo hg$captureOriginalGenerationInfo(ChunkCoord coord, IDimensionInfo provider) {
        BuildingInfo original = BuildingInfo.getBuildingInfo(coord, provider);
        CityAuditNativeGenerationRecorder.record(coord, provider, original);
        return original;
    }
}
