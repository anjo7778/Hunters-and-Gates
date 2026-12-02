package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.CityAuditNativeGenerationRecorder;
import com.huntersandgates.test.client.CityPhysicalAudit;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mcjty.lostcities.varia.ChunkCoord;
import mcjty.lostcities.worldgen.IDimensionInfo;
import mcjty.lostcities.worldgen.lost.BuildingInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Observes the one original result without a second planner query or replacement. */
@Pseudo
@Mixin(targets = "mcjty.lostcities.worldgen.LostCityTerrainFeature", remap = false)
public abstract class NativeCityGenerationMixin {
    @WrapOperation(method = "generate(Lnet/minecraft/server/level/WorldGenRegion;Lnet/minecraft/world/level/chunk/ChunkAccess;)V",
            at = @At(value = "INVOKE", target = "Lmcjty/lostcities/worldgen/lost/BuildingInfo;getBuildingInfo(Lmcjty/lostcities/varia/ChunkCoord;Lmcjty/lostcities/worldgen/IDimensionInfo;)Lmcjty/lostcities/worldgen/lost/BuildingInfo;"),
            require = 1, allow = 1)
    private BuildingInfo hg$captureOriginalGenerationInfo(ChunkCoord coord, IDimensionInfo provider, Operation<BuildingInfo> operation) {
        BuildingInfo original = operation.call(coord, provider);
        CityAuditNativeGenerationRecorder.record(coord, provider, original);
        CityPhysicalAudit.nativeSelection(coord, provider, original);
        return original;
    }
}
