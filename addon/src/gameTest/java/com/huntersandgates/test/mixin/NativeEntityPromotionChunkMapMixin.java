package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeEntityPromotionObservation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.IntFunction;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** All supplied arguments and returned futures come from original native invocations. */
@Mixin(ChunkMap.class)
public abstract class NativeEntityPromotionChunkMapMixin {
    @Shadow @Final private ServerLevel level;

    @WrapMethod(method = "prepareEntityTickingChunk(Lnet/minecraft/server/level/ChunkHolder;)Ljava/util/concurrent/CompletableFuture;", require = 1, allow = 1)
    private CompletableFuture<ChunkResult<LevelChunk>> huntersgates$entityPromotion(ChunkHolder holder,
            Operation<CompletableFuture<ChunkResult<LevelChunk>>> original) {
        NativeEntityPromotionObservation.Frame call = null;
        try { call = NativeEntityPromotionObservation.beginPrepare(this, level, holder); } catch (Throwable ignored) {}
        CompletableFuture<ChunkResult<LevelChunk>> value = null; boolean returned = false;
        try { value = original.call(holder); returned = true; return value; }
        finally { try { NativeEntityPromotionObservation.endPrepare(call, value, returned); } catch (Throwable ignored) {} }
    }

    @WrapMethod(method = "getChunkRangeFuture(Lnet/minecraft/server/level/ChunkHolder;ILjava/util/function/IntFunction;)Ljava/util/concurrent/CompletableFuture;", require = 1, allow = 1)
    private CompletableFuture<ChunkResult<List<ChunkAccess>>> huntersgates$entityRange(ChunkHolder holder, int radius,
            IntFunction<ChunkStatus> status, Operation<CompletableFuture<ChunkResult<List<ChunkAccess>>>> original) {
        NativeEntityPromotionObservation.Frame call = null;
        try { call = NativeEntityPromotionObservation.beginRange(this, holder, radius); } catch (Throwable ignored) {}
        CompletableFuture<ChunkResult<List<ChunkAccess>>> value = null; boolean returned = false;
        try { value = original.call(holder, radius, status); returned = true; return value; }
        finally { try { NativeEntityPromotionObservation.endRange(call, value, returned); } catch (Throwable ignored) {} }
    }

    @WrapOperation(method = "getChunkRangeFuture(Lnet/minecraft/server/level/ChunkHolder;ILjava/util/function/IntFunction;)Ljava/util/concurrent/CompletableFuture;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ChunkMap;getUpdatingChunkIfPresent(J)Lnet/minecraft/server/level/ChunkHolder;"),
            require = 1, allow = 1)
    private ChunkHolder huntersgates$originalDependencyHolder(ChunkMap map, long key, Operation<ChunkHolder> original) {
        ChunkHolder value = null; boolean returned = false;
        try { value = original.call(map, key); returned = true; return value; }
        finally { try { NativeEntityPromotionObservation.lookupReturned(map, key, value, returned); } catch (Throwable ignored) {} }
    }

    @WrapOperation(method = "getChunkRangeFuture(Lnet/minecraft/server/level/ChunkHolder;ILjava/util/function/IntFunction;)Ljava/util/concurrent/CompletableFuture;",
            at = @At(value = "INVOKE", target = "Ljava/util/function/IntFunction;apply(I)Ljava/lang/Object;"),
            require = 2, allow = 2)
    private Object huntersgates$originalDependencyStatus(IntFunction<?> function, int distance, Operation<Object> original) {
        Object value = null; boolean returned = false;
        try { value = original.call(function, distance); returned = true; return value; }
        finally { try { NativeEntityPromotionObservation.statusReturned(distance, value, returned); } catch (Throwable ignored) {} }
    }

    @WrapOperation(method = "getChunkRangeFuture(Lnet/minecraft/server/level/ChunkHolder;ILjava/util/function/IntFunction;)Ljava/util/concurrent/CompletableFuture;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/Util;sequence(Ljava/util/List;)Ljava/util/concurrent/CompletableFuture;"),
            require = 1, allow = 1)
    private CompletableFuture<List<ChunkResult<ChunkAccess>>> huntersgates$originalDependencyList(
            List<CompletableFuture<ChunkResult<ChunkAccess>>> values,
            Operation<CompletableFuture<List<ChunkResult<ChunkAccess>>>> original) {
        NativeEntityPromotionObservation.Frame call = null;
        try { call = NativeEntityPromotionObservation.sequenceArguments(values); } catch (Throwable ignored) {}
        CompletableFuture<List<ChunkResult<ChunkAccess>>> value = null; boolean returned = false;
        try { value = original.call(values); returned = true; return value; }
        finally { try { NativeEntityPromotionObservation.sequenceReturned(call, value, returned); } catch (Throwable ignored) {} }
    }
}
