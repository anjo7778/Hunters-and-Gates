package com.huntersandgates.society;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletionException;

/** Reads an existing completed FULL result without requesting terrain or waiting. */
public final class NativePresenceChunks {
    private NativePresenceChunks() {}

    public static boolean available(ServerLevel level, int blockX, int blockZ) {
        var holder = level.getChunkSource().chunkMap
                .getVisibleChunkIfPresent(ChunkPos.asLong(blockX >> 4, blockZ >> 4));
        if (holder == null) return false;
        try {
            var result = holder.getFullChunkFuture().getNow(null);
            return result != null && result.orElse(null) != null;
        } catch (CancellationException | CompletionException unavailable) {
            // Only an unavailable future is deferred; unrelated errors still propagate.
            return false;
        }
    }
}
