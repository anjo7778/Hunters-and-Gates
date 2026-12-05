package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeAsyncReadinessObservation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ChunkGenerationTask;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.spongepowered.asm.mixin.Mixin;

/** The original synchronous dependency call supplies the task and actual holder identities. */
@Mixin(ChunkGenerationTask.class)
public abstract class NativeAsyncOwnedDependencyObservationMixin {
    @WrapMethod(method="scheduleChunkInLayer(Lnet/minecraft/world/level/chunk/status/ChunkStatus;ZLnet/minecraft/server/level/GenerationChunkHolder;)Z",require=1,allow=1)
    private boolean huntersgates$ownedDependency(ChunkStatus status,boolean generation,GenerationChunkHolder holder,Operation<Boolean> original){
        String phase=status==ChunkStatus.BIOMES?"biomes":status==ChunkStatus.NOISE?"noise":null;
        var call=NativeAsyncReadinessObservation.beginDependency(this,holder,phase);boolean returned=false;
        try{boolean value=original.call(status,generation,holder);returned=true;return value;}
        finally{NativeAsyncReadinessObservation.endDependency(call,returned);}
    }
}
