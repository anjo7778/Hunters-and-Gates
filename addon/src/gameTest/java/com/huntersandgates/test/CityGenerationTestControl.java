package com.huntersandgates.test;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.chunk.ChunkAccess;

/** Development-only fault injection; the original native feature work always executes first. */
public final class CityGenerationTestControl {
    @FunctionalInterface public interface Observer {
        CompletableFuture<ChunkAccess> after(ServerLevel level, StaticCache2D<GenerationChunkHolder> cache,
                ChunkAccess chunk, CompletableFuture<ChunkAccess> nativeResult);
    }
    private static final AtomicReference<Observer> OBSERVER = new AtomicReference<>();
    private CityGenerationTestControl() {}
    public static void install(Observer observer) {
        if (!OBSERVER.compareAndSet(null, observer)) throw new IllegalStateException("A native generation regression is already active");
    }
    public static void remove(Observer observer) { OBSERVER.compareAndSet(observer, null); }
    public static CompletableFuture<ChunkAccess> after(ServerLevel level, StaticCache2D<GenerationChunkHolder> cache,
            ChunkAccess chunk, CompletableFuture<ChunkAccess> nativeResult) {
        Observer observer = OBSERVER.get();
        return observer == null ? nativeResult : observer.after(level, cache, chunk, nativeResult);
    }
}
