package com.huntersandgates.worldgen.lostcities.mixin;

import com.huntersandgates.worldgen.CityStructureReferenceFacts;
import com.huntersandgates.worldgen.CityStructureReferenceOracle;
import com.huntersandgates.worldgen.WorldCityServer;
import mcjty.lostcities.api.MultiPos;
import mcjty.lostcities.varia.ChunkCoord;
import mcjty.lostcities.worldgen.lost.StructureAvoidance;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Coordinated worlds use complete immutable references before native cache
 * decisions. Surveyed legacy worlds retain the narrow SINGLE correction: native
 * 8.4.8 subtracts its (-1, -1) marker as an offset, shifting the reference search.
 */
@Pseudo
@Mixin(targets = "mcjty.lostcities.worldgen.lost.StructureAvoidance", remap = false)
public abstract class StructureAvoidanceMixin {
    @Inject(method = "check(Lmcjty/lostcities/varia/ChunkCoord;Lmcjty/lostcities/api/MultiPos;Lnet/minecraft/world/level/WorldGenLevel;)Lmcjty/lostcities/worldgen/lost/StructureAvoidance$Result;",
            at = @At("HEAD"), cancellable = true, require = 1, allow = 1)
    private static void hg$completeCoordinatedFootprint(ChunkCoord coord, MultiPos position, WorldGenLevel world,
                                                      CallbackInfoReturnable<StructureAvoidance.Result> callback) {
        if (world == null || !Level.OVERWORLD.equals(coord.dimension())) return;
        ServerLevel level = world.getLevel();
        if (level == null || !Level.OVERWORLD.equals(level.dimension())
                || WorldCityServer.coordinatedDomainsFor(level).isEmpty()) return;
        CityStructureReferenceFacts.Decision decision;
        try {
            var footprint = CityStructureReferenceFacts.Footprint.of(coord.chunkX(), coord.chunkZ(),
                    position.x(), position.z(), position.w(), position.h(), position.isMulti());
            decision = CityStructureReferenceOracle.classify(level, footprint);
        } catch (IllegalArgumentException | ArithmeticException invalid) {
            // An invalid native footprint must never seed the permanent partial
            // multibuilding cache in a coordinated world.
            decision = CityStructureReferenceFacts.Decision.UNKNOWN;
        }
        switch (decision) {
            case NONE -> callback.setReturnValue(StructureAvoidance.Result.NONE);
            case DIRECT -> callback.setReturnValue(StructureAvoidance.Result.DIRECT);
            case ADJACENT -> callback.setReturnValue(StructureAvoidance.Result.ADJACENT);
            case UNKNOWN -> callback.setReturnValue(StructureAvoidance.Result.UNKNOWN);
            case NOT_APPLICABLE -> { }
        }
    }

    @Redirect(method = "check(Lmcjty/lostcities/varia/ChunkCoord;Lmcjty/lostcities/api/MultiPos;Lnet/minecraft/world/level/WorldGenLevel;)Lmcjty/lostcities/worldgen/lost/StructureAvoidance$Result;",
            at = @At(value = "INVOKE", target = "Lmcjty/lostcities/api/MultiPos;x()I"), require = 1, allow = 1)
    private static int hg$singleChunkXOffset(MultiPos position, ChunkCoord coord, MultiPos original, WorldGenLevel world) {
        return hg$surveyedSingleChunk(position, coord, world) ? 0 : position.x();
    }

    @Redirect(method = "check(Lmcjty/lostcities/varia/ChunkCoord;Lmcjty/lostcities/api/MultiPos;Lnet/minecraft/world/level/WorldGenLevel;)Lmcjty/lostcities/worldgen/lost/StructureAvoidance$Result;",
            at = @At(value = "INVOKE", target = "Lmcjty/lostcities/api/MultiPos;z()I"), require = 1, allow = 1)
    private static int hg$singleChunkZOffset(MultiPos position, ChunkCoord coord, MultiPos original, WorldGenLevel world) {
        return hg$surveyedSingleChunk(position, coord, world) ? 0 : position.z();
    }

    @Unique
    private static boolean hg$surveyedSingleChunk(MultiPos position, ChunkCoord coord, WorldGenLevel world) {
        if (!position.isSingle() || world == null || !Level.OVERWORLD.equals(coord.dimension())) return false;
        ServerLevel level = world.getLevel();
        // A published survey implies a validated owned profile. Legacy schema-1
        // worlds and unrelated native worlds retain
        // their original behavior. Never query native profiles or chunks here.
        return level != null && Level.OVERWORLD.equals(level.dimension())
                && WorldCityServer.terrainFor(level).isPresent();
    }
}
