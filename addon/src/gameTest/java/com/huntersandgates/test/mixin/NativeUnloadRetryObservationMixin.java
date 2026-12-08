package com.huntersandgates.test.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import java.util.Queue;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Test-only bounded observation. No native result, future, reference count,
 * queue entry, save, task execution, ticket, or timing limit is changed. */
@Mixin(ChunkMap.class)
public abstract class NativeUnloadRetryObservationMixin {
    @Shadow @Final ServerLevel level;
    @Shadow @Final private Long2ObjectLinkedOpenHashMap<ChunkHolder> pendingUnloads;
    @Shadow @Final private Queue<Runnable> unloadQueue;
    @Unique private static final boolean huntersgates$traceUnload =
            Boolean.getBoolean("huntersgates.nativeUnloadRetryTrace");
    @Unique private long huntersgates$unloadCallbacks, huntersgates$notReadyCallbacks;
    @Unique private int huntersgates$unloadSamples;

    // Pinned NeoForge 21.1.259 bytecode: the sole readiness invocation in this
    // callback is at offset 1; false invokes scheduleUnload at offset 10.
    @WrapOperation(method = "lambda$scheduleUnload$12(Lnet/minecraft/server/level/ChunkHolder;J)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ChunkHolder;isReadyForSaving()Z"),
            require = 1)
    private boolean huntersgates$observeNativeUnloadReady(ChunkHolder holder, Operation<Boolean> original,
            @Local(argsOnly = true) long key) {
        if (!huntersgates$traceUnload || huntersgates$unloadSamples >= 64)
            return original.call(holder);
        var server = level.getServer();
        boolean stopped = server.isStopped();
        if (!stopped) return original.call(holder);

        // These are passive snapshots on either side of the one original call,
        // not an atomic recreation or replacement of its readiness predicate.
        int referencesBefore = holder.getGenerationRefCount();
        var futureBefore = holder.getSaveSyncFuture();
        boolean doneBefore = futureBefore.isDone();
        boolean ready = original.call(holder);

        if (huntersgates$unloadCallbacks < Long.MAX_VALUE) huntersgates$unloadCallbacks++;
        if (!ready && huntersgates$notReadyCallbacks < Long.MAX_VALUE) huntersgates$notReadyCallbacks++;
        long retries = huntersgates$notReadyCallbacks;
        boolean retrySample = !ready && (retries <= 16 || (retries & (retries - 1)) == 0);
        if (huntersgates$unloadCallbacks > 4 && !retrySample) return ready;
        huntersgates$unloadSamples++;

        int referencesAfter = holder.getGenerationRefCount();
        var futureAfter = holder.getSaveSyncFuture();
        var position = holder.getPos();
        LogUtils.getLogger().info("HG_NATIVE_UNLOAD_OBSERVATION sample={} callbacks={} notReady={} nativeReady={}"
                        + " stoppedBefore={} stoppedAfter={} dimension={} gameTick={} holderIdentity={} key={} pos={},{} keyMatches={}"
                        + " pendingSameHolder={} pendingCount={} refsBefore={} refsAfter={} futureBefore={} futureAfter={} sameFuture={}"
                        + " doneBefore={} doneAfter={} futureExceptional={} futureCancelled={} unloadQueueEmpty={} serverThread={}",
                huntersgates$unloadSamples, huntersgates$unloadCallbacks, retries, ready,
                stopped, server.isStopped(), level.dimension().location(), level.getGameTime(), System.identityHashCode(holder),
                key, position.x, position.z, position.toLong() == key, pendingUnloads.get(key) == holder, pendingUnloads.size(),
                referencesBefore, referencesAfter, System.identityHashCode(futureBefore), System.identityHashCode(futureAfter),
                futureBefore == futureAfter, doneBefore, futureAfter.isDone(), futureAfter.isCompletedExceptionally(),
                futureAfter.isCancelled(), unloadQueue.isEmpty(), server.isSameThread());
        return ready;
    }
}
