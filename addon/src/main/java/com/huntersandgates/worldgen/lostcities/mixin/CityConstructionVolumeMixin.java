package com.huntersandgates.worldgen.lostcities.mixin;

import com.huntersandgates.worldgen.CityFoundations;
import com.huntersandgates.worldgen.CityConstructionProtection;
import com.huntersandgates.worldgen.lostcities.LostCitiesIntegration;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mcjty.lostcities.worldgen.ChunkHeightmap;
import mcjty.lostcities.worldgen.LostCityTerrainFeature;
import mcjty.lostcities.worldgen.lost.BuildingInfo;
import mcjty.lostcities.worldgen.lost.Transform;
import mcjty.lostcities.worldgen.lost.cityassets.IBuildingPart;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Captures actual native bottom planes once and supports them after the native driver has committed. */
@Pseudo
@Mixin(targets = "mcjty.lostcities.worldgen.LostCityTerrainFeature", remap = false)
public abstract class CityConstructionVolumeMixin {
    @WrapMethod(method = "generate(Lnet/minecraft/server/level/WorldGenRegion;Lnet/minecraft/world/level/chunk/ChunkAccess;)V")
    private void huntersgates$supportCommittedConstruction(WorldGenRegion region, ChunkAccess chunk, Operation<Void> original) {
        try (var scope = CityFoundations.begin(region, chunk)) {
            original.call(region, chunk);
            CityFoundations.complete(scope);
        } catch (RuntimeException | Error failure) {
            CityConstructionProtection.constructionFailed(region, chunk, failure);
            throw failure;
        }
    }

    @WrapOperation(method = "generateBuilding(Lmcjty/lostcities/worldgen/lost/BuildingInfo;Lmcjty/lostcities/worldgen/ChunkHeightmap;Lnet/minecraft/world/level/chunk/ChunkAccess;)V",
            at = @At(value = "INVOKE", target = "Lmcjty/lostcities/worldgen/lost/BuildingInfo;getBuildingBottomHeight()I"),
            require = 1, allow = 1)
    private int huntersgates$captureOriginalBuildingBottom(BuildingInfo info, Operation<Integer> original) {
        int bottom = original.call(info);
        if (huntersgates$ownedNativeCity(info)) {
            int ground = info.getCityGroundLevel();
            CityFoundations.building(info.coord.chunkX(), info.coord.chunkZ(), bottom, ground,
                    ground + (info.getNumFloors() + 1) * LostCityTerrainFeature.FLOORHEIGHT);
        }
        return bottom;
    }

    @Inject(method = "generateStreet(Lmcjty/lostcities/worldgen/lost/BuildingInfo;Lmcjty/lostcities/worldgen/ChunkHeightmap;)V",
            at = @At("HEAD"), require = 1, allow = 1)
    private void huntersgates$captureStreetGrade(BuildingInfo info, ChunkHeightmap heightmap, CallbackInfo callback) {
        if (huntersgates$ownedNativeCity(info))
            CityFoundations.street(info.coord.chunkX(), info.coord.chunkZ(), info.getCityGroundLevel());
    }

    @WrapOperation(method = "generateStreetSlopeSection(Lmcjty/lostcities/worldgen/lost/BuildingInfo;ILmcjty/lostcities/worldgen/lost/Direction;)V",
            at = @At(value = "INVOKE", target = "Lmcjty/lostcities/worldgen/LostCityTerrainFeature;generatePart(Lmcjty/lostcities/worldgen/lost/BuildingInfo;Lmcjty/lostcities/worldgen/lost/cityassets/IBuildingPart;Lmcjty/lostcities/worldgen/lost/Transform;IIILmcjty/lostcities/worldgen/LostCityTerrainFeature$HardAirSetting;)I"),
            require = 1, allow = 1)
    private int huntersgates$captureActualSlope(LostCityTerrainFeature feature, BuildingInfo info, IBuildingPart part,
                                               Transform transform, int x, int y, int z,
                                               LostCityTerrainFeature.HardAirSetting air, Operation<Integer> original) {
        int top = original.call(feature, info, part, transform, x, y, z, air);
        if (huntersgates$ownedNativeCity(info))
            CityFoundations.streetSlope(info.coord.chunkX(), info.coord.chunkZ(), y, top, feature.getDriver()::getBlock);
        return top;
    }

    @Unique
    private static boolean huntersgates$ownedNativeCity(BuildingInfo info) {
        return info.isCity && !info.hasDirectStructureAvoidance() && LostCitiesIntegration.PROFILE.equals(info.profile.getName());
    }
}
