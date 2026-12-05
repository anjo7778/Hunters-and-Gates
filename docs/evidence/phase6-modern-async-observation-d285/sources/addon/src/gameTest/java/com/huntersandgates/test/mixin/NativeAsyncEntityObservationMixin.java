package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeAsyncReadinessObservation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.concurrent.CompletableFuture;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.entity.ChunkEntities;
import net.minecraft.world.level.chunk.storage.EntityStorage;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(EntityStorage.class)
public abstract class NativeAsyncEntityObservationMixin {
    @WrapMethod(method="loadEntities(Lnet/minecraft/world/level/ChunkPos;)Ljava/util/concurrent/CompletableFuture;",require=1)
    private CompletableFuture<ChunkEntities<Entity>> huntersgates$entities(ChunkPos position,Operation<CompletableFuture<ChunkEntities<Entity>>> original){
        var call=NativeAsyncReadinessObservation.requestAt(this,NativeAsyncReadinessObservation.ENTITY,position);
        CompletableFuture<ChunkEntities<Entity>> value=null;boolean returned=false;
        try{value=original.call(position);returned=true;return value;}
        finally{NativeAsyncReadinessObservation.returned(call,value,returned);}
    }
}
