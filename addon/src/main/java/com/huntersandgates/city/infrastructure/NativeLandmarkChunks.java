package com.huntersandgates.city.infrastructure;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/** Non-loading readiness for the exact radius-two region held by pinned SLR Dungeons.
 * The native handler retains its pending job and its own ticket until construction.
 */
public final class NativeLandmarkChunks {
    public static final int NATIVE_HELD_RADIUS = 2;
    private NativeLandmarkChunks() {}
    public static boolean ready(ServerLevel level, BlockPos center) {
        ChunkPos chunk = new ChunkPos(center);
        for (int x = -NATIVE_HELD_RADIUS; x <= NATIVE_HELD_RADIUS; x++)
            for (int z = -NATIVE_HELD_RADIUS; z <= NATIVE_HELD_RADIUS; z++)
                if (level.getChunkSource().getChunkNow(chunk.x + x, chunk.z + z) == null)
                    return false;
        return true;
    }
}
