package com.huntersandgates.worldgen;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.IOWorker;

/** Narrow owner bridges; none installs a world-generation policy. */
public final class LivingNativeStorageAccess {
    private LivingNativeStorageAccess() {}

    public interface ChunkStorageOwner {
        IOWorker huntersgates$livingWorker();
    }

    public interface Worker {
        CompletableFuture<Void> huntersgates$livingPreflight(List<ChunkPos> positions);
        CompletableFuture<Map<Long, CompoundTag>> huntersgates$livingFlushAndReadback(List<ChunkPos> positions);
    }

    /** Called only from the storage owner's serialized I/O mailbox. */
    public interface Regions {
        void huntersgates$livingPreflight(List<ChunkPos> positions) throws IOException;
        Map<Long, CompoundTag> huntersgates$livingReopenAndRead(List<ChunkPos> positions) throws IOException;
    }
}
