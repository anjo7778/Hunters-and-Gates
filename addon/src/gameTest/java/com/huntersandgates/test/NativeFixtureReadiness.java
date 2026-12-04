package com.huntersandgates.test;

import java.util.Collection;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/** Read-only fixture diagnostics: never requests a chunk or changes native visibility. */
final class NativeFixtureReadiness {
    private NativeFixtureReadiness() {}
    static String describe(ServerLevel level, Collection<Long> chunks, int y, long started) {
        long io = chunks.stream().filter(level::areEntitiesLoaded).count();
        long ticking = chunks.stream().filter(k -> level.isPositionEntityTicking(new BlockPos(ChunkPos.getX(k) * 16 + 8, y, ChunkPos.getZ(k) * 16 + 8))).count();
        long distance = chunks.stream().filter(k -> level.getChunkSource().chunkMap.getDistanceManager().inEntityTickingRange(k)).count();
        return "chunks=" + chunks.size() + "/io=" + io + "/ticking=" + ticking + "/distance=" + distance
                + "/wall_ms=" + (System.nanoTime() - started) / 1_000_000 + "/game_tick=" + level.getGameTime();
    }
}
