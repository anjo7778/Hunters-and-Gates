package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeAsyncReadinessObservation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ChunkMap.class)
public abstract class NativeAsyncTickingObservationMixin {
    @WrapMethod(method="prepareEntityTickingChunk(Lnet/minecraft/server/level/ChunkHolder;)Ljava/util/concurrent/CompletableFuture;",require=1)
    private CompletableFuture<ChunkResult<LevelChunk>> huntersgates$ticking(ChunkHolder holder,Operation<CompletableFuture<ChunkResult<LevelChunk>>> original){
        var call=NativeAsyncReadinessObservation.tickingRequest(this,holder);
        CompletableFuture<ChunkResult<LevelChunk>> value=null;boolean returned=false;
        try{value=original.call(holder);returned=true;return value;}
        finally{NativeAsyncReadinessObservation.returned(call,value,returned);}
    }
}
