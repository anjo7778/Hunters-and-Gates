package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeEntityPromotionObservation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.world.level.chunk.LevelChunk;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkHolder.class)
public abstract class NativeEntityPromotionChunkHolderMixin {
    @Shadow private volatile CompletableFuture<ChunkResult<LevelChunk>> entityTickingChunkFuture;

    @Inject(method = "updateFutures(Lnet/minecraft/server/level/ChunkMap;Ljava/util/concurrent/Executor;)V",
            at = @At(value = "FIELD", target = "Lnet/minecraft/server/level/ChunkHolder;entityTickingChunkFuture:Ljava/util/concurrent/CompletableFuture;",
                    opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER), require = 2, allow = 2)
    private void huntersgates$actualEntityFutureAssignment(ChunkMap map, Executor executor, CallbackInfo callback) {
        try { NativeEntityPromotionObservation.assigned(map, (ChunkHolder)(Object)this, entityTickingChunkFuture); }
        catch (Throwable ignored) {}
    }

    @WrapMethod(method = "scheduleFullChunkPromotion(Lnet/minecraft/server/level/ChunkMap;Ljava/util/concurrent/CompletableFuture;Ljava/util/concurrent/Executor;Lnet/minecraft/server/level/FullChunkStatus;)V",
            require = 1, allow = 1)
    private void huntersgates$originalPromotion(ChunkMap map, CompletableFuture<ChunkResult<LevelChunk>> future,
            Executor executor, FullChunkStatus status, Operation<Void> original) {
        NativeEntityPromotionObservation.Frame call = null;
        try { call = NativeEntityPromotionObservation.beginPromotion(map, (ChunkHolder)(Object)this, future, status); }
        catch (Throwable ignored) {}
        boolean returned = false;
        try { original.call(map, future, executor, status); returned = true; }
        finally { try { NativeEntityPromotionObservation.endPromotion(call, returned); } catch (Throwable ignored) {} }
    }

    @WrapOperation(method = "scheduleFullChunkPromotion(Lnet/minecraft/server/level/ChunkMap;Ljava/util/concurrent/CompletableFuture;Ljava/util/concurrent/Executor;Lnet/minecraft/server/level/FullChunkStatus;)V",
            at = @At(value = "INVOKE", target = "Ljava/util/concurrent/CompletableFuture;thenRunAsync(Ljava/lang/Runnable;Ljava/util/concurrent/Executor;)Ljava/util/concurrent/CompletableFuture;"),
            require = 1, allow = 1)
    private CompletableFuture<Void> huntersgates$originalConfirmationDelivery(CompletableFuture<Void> receiver,
            Runnable action, Executor executor, Operation<CompletableFuture<Void>> original) {
        CompletableFuture<Void> value = null; boolean returned = false;
        try { value = original.call(receiver, action, executor); returned = true; return value; }
        finally { try { NativeEntityPromotionObservation.confirmationReturned(receiver, value, returned); } catch (Throwable ignored) {} }
    }
}
