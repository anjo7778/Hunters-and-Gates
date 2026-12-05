package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeAsyncReadinessObservation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkGenerationTask;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ChunkMap.class)
public abstract class NativeAsyncTickingObservationMixin {
    @Inject(method="scheduleGenerationTask(Lnet/minecraft/world/level/chunk/status/ChunkStatus;Lnet/minecraft/world/level/ChunkPos;)Lnet/minecraft/server/level/ChunkGenerationTask;",
            at=@At("RETURN"),require=1,allow=1)
    private void huntersgates$centerTask(ChunkStatus status,ChunkPos position,CallbackInfoReturnable<ChunkGenerationTask> result){
        NativeAsyncReadinessObservation.centerTaskReturned(this,position,result.getReturnValue(),status==ChunkStatus.FULL);
    }
    @WrapMethod(method="prepareEntityTickingChunk(Lnet/minecraft/server/level/ChunkHolder;)Ljava/util/concurrent/CompletableFuture;",require=1)
    private CompletableFuture<ChunkResult<LevelChunk>> huntersgates$ticking(ChunkHolder holder,Operation<CompletableFuture<ChunkResult<LevelChunk>>> original){
        var call=NativeAsyncReadinessObservation.tickingRequest(this,holder);
        CompletableFuture<ChunkResult<LevelChunk>> value=null;boolean returned=false;
        try{value=original.call(holder);returned=true;return value;}
        finally{NativeAsyncReadinessObservation.returned(call,value,returned);}
    }
}
