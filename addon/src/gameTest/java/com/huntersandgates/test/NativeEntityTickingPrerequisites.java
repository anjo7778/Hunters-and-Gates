package com.huntersandgates.test;

import java.util.Collection;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/** Complete the native promotion already requested by the fixture's existing
 * forced chunks. FULL alone does not finish the original entity-ticking
 * neighborhood. No tickets, game ticks or gameplay deadlines are added. */
final class NativeEntityTickingPrerequisites {
    private NativeEntityTickingPrerequisites() {}
    static void complete(ServerLevel level,Collection<ChunkPos> chunks){
        var cache=level.getChunkSource();
        // Apply the original force tickets through the native task dispatcher.
        cache.pollTask();
        var futures=chunks.stream().map(chunk->{
            var holder=cache.chunkMap.getVisibleChunkIfPresent(chunk.toLong());
            if(holder==null)throw new IllegalStateException("Original forced chunk has no native holder: "+chunk);
            return holder.getEntityTickingChunkFuture();
        }).toList();
        var complete=CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
        level.getServer().managedBlock(complete::isDone);
        complete.join();
        for(var future:futures)if(!future.join().isSuccess())
            throw new IllegalStateException("Original forced chunk did not complete its native entity-ticking promotion");
    }
}
