package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeAsyncReadinessObservation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.BitSet;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StreamTagVisitor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.IOWorker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Forwards each existing operation once, including the existing native region join. */
@Mixin(IOWorker.class)
public abstract class NativeAsyncIoObservationMixin {
    @WrapMethod(method="scanChunk(Lnet/minecraft/world/level/ChunkPos;Lnet/minecraft/nbt/StreamTagVisitor;)Ljava/util/concurrent/CompletableFuture;",require=1)
    private CompletableFuture<Void> huntersgates$scan(ChunkPos position,StreamTagVisitor visitor,Operation<CompletableFuture<Void>> original){
        var call=NativeAsyncReadinessObservation.requestAt(this,NativeAsyncReadinessObservation.SCAN,position);
        CompletableFuture<Void> value=null;boolean returned=false;
        try{value=original.call(position,visitor);returned=true;return value;}
        finally{NativeAsyncReadinessObservation.returned(call,value,returned);}
    }
    @WrapMethod(method="loadAsync(Lnet/minecraft/world/level/ChunkPos;)Ljava/util/concurrent/CompletableFuture;",require=1)
    private CompletableFuture<Optional<CompoundTag>> huntersgates$load(ChunkPos position,Operation<CompletableFuture<Optional<CompoundTag>>> original){
        var call=NativeAsyncReadinessObservation.requestAt(this,NativeAsyncReadinessObservation.LOAD,position);
        CompletableFuture<Optional<CompoundTag>> value=null;boolean returned=false;
        try{value=original.call(position);returned=true;return value;}
        finally{NativeAsyncReadinessObservation.returned(call,value,returned);}
    }
    @WrapMethod(method="getOrCreateOldDataForRegion(II)Ljava/util/concurrent/CompletableFuture;",require=1)
    private CompletableFuture<BitSet> huntersgates$region(int x,int z,Operation<CompletableFuture<BitSet>> original){
        var call=NativeAsyncReadinessObservation.request(this,NativeAsyncReadinessObservation.REGION,x,z);
        CompletableFuture<BitSet> value=null;boolean returned=false;
        try{value=original.call(x,z);returned=true;return value;}
        finally{NativeAsyncReadinessObservation.returned(call,value,returned);}
    }
    @WrapMethod(method="isOldChunkAround(Lnet/minecraft/world/level/ChunkPos;I)Z",require=1)
    private boolean huntersgates$oldCheck(ChunkPos position,int radius,Operation<Boolean> original){
        var call=NativeAsyncReadinessObservation.beginOld(this,position,radius);
        boolean value=false,returned=false;
        try{value=original.call(position,radius);returned=true;return value;}
        finally{NativeAsyncReadinessObservation.endOld(call,returned,value);}
    }
    @WrapOperation(method="isOldChunkAround(Lnet/minecraft/world/level/ChunkPos;I)Z",
            at=@At(value="INVOKE",target="Ljava/util/concurrent/CompletableFuture;join()Ljava/lang/Object;",remap=false),require=1,allow=1)
    private Object huntersgates$originalRegionJoin(CompletableFuture<?> future,Operation<Object> original){
        var call=NativeAsyncReadinessObservation.beginJoin(future);boolean returned=false;
        try{Object value=original.call(future);returned=true;return value;}
        finally{NativeAsyncReadinessObservation.endJoin(call,returned);}
    }
}
