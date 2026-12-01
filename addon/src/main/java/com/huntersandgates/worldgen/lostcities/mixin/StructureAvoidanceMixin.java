package com.huntersandgates.worldgen.lostcities.mixin;

import com.huntersandgates.worldgen.WorldCityServer;
import mcjty.lostcities.api.MultiPos;
import mcjty.lostcities.varia.ChunkCoord;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Native 8.4.8 subtracts SINGLE's (-1, -1) marker as a footprint offset, shifting
 * its reference search by one chunk. Normalize only those two subtractions;
 * the original MultiPos must still select the native single-chunk branch.
 */
@Pseudo
@Mixin(targets = "mcjty.lostcities.worldgen.lost.StructureAvoidance", remap = false)
public abstract class StructureAvoidanceMixin {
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
        // A published survey implies the validated owned profile and schema-2
        // activation. Legacy schema-1 worlds and unrelated native worlds retain
        // their original behavior. Never query native profiles or chunks here.
        return level != null && Level.OVERWORLD.equals(level.dimension())
                && WorldCityServer.terrainFor(level).isPresent();
    }
}
