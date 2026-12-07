package com.huntersandgates.worldgen.lostcities.mixin;

import com.huntersandgates.worldgen.CityGenerationCoordinator;
import com.huntersandgates.city.infrastructure.ModernFeatureCoordinator;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ChunkTaskPriorityQueueSorter;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StaticCache2D;
import net.minecraft.util.thread.BlockableEventLoop;
import net.minecraft.util.thread.ProcessorHandle;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.status.ChunkStep;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Hooks native asynchronous and synchronous chunk requests at their shared FEATURES stage. */
@Mixin(ChunkMap.class)
public abstract class ChunkMapCityGenerationMixin {
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private BlockableEventLoop<Runnable> mainThreadExecutor;
    @Shadow @Final private ProcessorHandle<ChunkTaskPriorityQueueSorter.Message<Runnable>> worldgenMailbox;

    @ModifyVariable(method = "processUnloads", at = @At("HEAD"), argsOnly = true, require = 1, allow = 1)
    private BooleanSupplier huntersgates$yieldDrainingUnloads(BooleanSupplier nativeBudget) {
        BooleanSupplier ownedBudget = CityGenerationCoordinator.limitUnloadPass(level, nativeBudget);
        return CityGenerationCoordinator.limitObservedNativeShutdownPass(level, ownedBudget);
    }

    @WrapOperation(method = "lambda$scheduleUnload$12(Lnet/minecraft/server/level/ChunkHolder;J)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ChunkHolder;isReadyForSaving()Z"),
            require = 1)
    private boolean huntersgates$observeNativeShutdownRetry(ChunkHolder holder, Operation<Boolean> original,
            @Local(argsOnly = true) long key) {
        if (!level.getServer().isStopped()) return original.call(holder);
        var saveFutureBefore = holder.getSaveSyncFuture();
        boolean ready = original.call(holder);
        if (!ready) CityGenerationCoordinator.observedNativeShutdownRetry(level, holder, key, saveFutureBefore);
        return ready;
    }

    @WrapMethod(method = "applyStep", require = 1)
    private CompletableFuture<ChunkAccess> huntersgates$coordinateFeatures(GenerationChunkHolder holder,
            ChunkStep step, StaticCache2D<GenerationChunkHolder> cache,
            Operation<CompletableFuture<ChunkAccess>> original) {
        if (step.targetStatus() == ChunkStatus.CARVERS
                && com.huntersandgates.city.infrastructure.ModernWorldServer.usesCanonicalFeatures(level)) {
            return original.call(holder,step,cache).thenApply(chunk->{
                ModernFeatureCoordinator.captureTerrain(level,mainThreadExecutor,worldgenMailbox,chunk);
                return chunk;
            });
        }
        if (step.targetStatus() != ChunkStatus.FEATURES) return original.call(holder, step, cache);
        return CityGenerationCoordinator.features(level, (ChunkMap) (Object) this, mainThreadExecutor,
                worldgenMailbox, holder, () -> ModernFeatureCoordinator.features(level,mainThreadExecutor,
                        worldgenMailbox,holder,()->original.call(holder,step,cache)));
    }
}
