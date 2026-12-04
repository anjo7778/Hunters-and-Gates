package com.huntersandgates.worldgen.living.mixin;

import com.huntersandgates.worldgen.LivingNativeStorageAccess;
import com.mojang.datafixers.util.Either;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.IOWorker;
import net.minecraft.world.level.chunk.storage.RegionFileStorage;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(IOWorker.class)
public abstract class LivingIOWorkerMixin implements LivingNativeStorageAccess.Worker {
    @Shadow @Final private RegionFileStorage storage;
    @Shadow @Final private Map<ChunkPos, ?> pendingWrites;
    @Shadow @Final private AtomicBoolean shutdownRequested;
    @Shadow public abstract CompletableFuture<Void> synchronize(boolean flush);
    @Shadow private <T> CompletableFuture<T> submitTask(Supplier<Either<T, Exception>> task) {
        throw new AssertionError("Mixin shadow");
    }

    @Override public CompletableFuture<Void> huntersgates$livingPreflight(List<ChunkPos> positions) {
        var fixed = List.copyOf(positions);
        if (shutdownRequested.get()) return CompletableFuture.failedFuture(new IOException("Native storage is closing"));
        return submitTask(() -> {
            try {
                ((LivingNativeStorageAccess.Regions) (Object) storage).huntersgates$livingPreflight(fixed);
                return Either.left(null);
            } catch (Exception failed) {
                return Either.right(failed);
            }
        });
    }

    @Override public CompletableFuture<Map<Long, CompoundTag>> huntersgates$livingFlushAndReadback(List<ChunkPos> positions) {
        var fixed = List.copyOf(positions);
        if (shutdownRequested.get()) return CompletableFuture.failedFuture(new IOException("Native storage is closing"));
        return synchronize(true).thenCompose(ignored -> submitTask(() -> {
            try {
                // A read must never be satisfied by the pending-write echo.
                for (var pos : fixed) if (pendingWrites.containsKey(pos))
                    throw new IOException("An affected native chunk was queued again during durable verification: " + pos);
                return Either.left(((LivingNativeStorageAccess.Regions) (Object) storage).huntersgates$livingReopenAndRead(fixed));
            } catch (Exception failed) {
                return Either.right(failed);
            }
        }));
    }
}
