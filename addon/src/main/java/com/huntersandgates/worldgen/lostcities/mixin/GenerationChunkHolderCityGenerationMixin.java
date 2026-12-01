package com.huntersandgates.worldgen.lostcities.mixin;

import com.huntersandgates.worldgen.CityGenerationCoordinator;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import net.minecraft.server.level.ChunkGenerationTask;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Releases native claims on explicit coordinator cancellation without publishing a false status. */
@Mixin(GenerationChunkHolder.class)
public abstract class GenerationChunkHolderCityGenerationMixin {
    @Shadow @Final private AtomicReference<ChunkGenerationTask> task;
    @Shadow private void failAndClearPendingFuturesBetween(ChunkStatus lower, ChunkStatus upper) { throw new AssertionError(); }

    @ModifyArg(method = "applyStep", at = @At(value = "INVOKE",
            target = "Ljava/util/concurrent/CompletableFuture;handle(Ljava/util/function/BiFunction;)Ljava/util/concurrent/CompletableFuture;"),
            index = 0, require = 1)
    private BiFunction<ChunkAccess, Throwable, ChunkResult<ChunkAccess>> huntersgates$releaseCancelledCityClaims(
            BiFunction<ChunkAccess, Throwable, ChunkResult<ChunkAccess>> original) {
        return (chunk, error) -> {
            boolean shutdown = CityGenerationCoordinator.isShutdownCancellation(error);
            if (shutdown || CityGenerationCoordinator.isCoordinatorFailure(error)) {
                ChunkGenerationTask current = task.get();
                if (current != null) current.markForCancellation();
                failAndClearPendingFuturesBetween(ChunkStatus.CARVERS, ChunkStatus.FULL);
                if (shutdown) return GenerationChunkHolder.UNLOADED_CHUNK;
            }
            return original.apply(chunk, error);
        };
    }
}
