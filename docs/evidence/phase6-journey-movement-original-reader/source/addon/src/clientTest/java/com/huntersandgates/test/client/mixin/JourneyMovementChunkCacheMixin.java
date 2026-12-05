package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.JourneyMovementChunkObservation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Existing calls only. No future inspection or additional cache/holder lookup. */
@Mixin(ServerChunkCache.class)
public abstract class JourneyMovementChunkCacheMixin {
    @WrapMethod(method="getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;",require=1,allow=1)
    private ChunkAccess hg$scopeOriginalCache(int x,int z,ChunkStatus status,boolean create,Operation<ChunkAccess> original){
        var scope=JourneyMovementChunkObservation.beginCache((ServerChunkCache)(Object)this,x,z,status,create);
        boolean returned=false;ChunkAccess value=null;
        try{value=original.call(x,z,status,create);returned=true;return value;}
        finally{JourneyMovementChunkObservation.endCache(scope,returned,value);}
    }

    @WrapMethod(method="getChunkFutureMainThread(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Ljava/util/concurrent/CompletableFuture;",require=1,allow=1)
    private CompletableFuture<ChunkResult<ChunkAccess>> hg$scopeOriginalFactory(int x,int z,ChunkStatus status,boolean create,
            Operation<CompletableFuture<ChunkResult<ChunkAccess>>> original){
        var scope=JourneyMovementChunkObservation.beginFactory((ServerChunkCache)(Object)this,x,z,status,create);
        boolean returned=false;CompletableFuture<ChunkResult<ChunkAccess>> value=null;
        try{value=original.call(x,z,status,create);returned=true;return value;}
        finally{JourneyMovementChunkObservation.endFactory(scope,returned,value);}
    }

    @WrapOperation(method="getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;",
            at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerChunkCache;getVisibleChunkIfPresent(J)Lnet/minecraft/server/level/ChunkHolder;"),
            require=1,allow=1)
    private ChunkHolder hg$observeOriginalCacheHolder(ServerChunkCache cache,long key,Operation<ChunkHolder> original){
        ChunkHolder value=original.call(cache,key);
        JourneyMovementChunkObservation.holderReturned(cache,key,value,false);return value;
    }

    @WrapOperation(method="getChunkFutureMainThread(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Ljava/util/concurrent/CompletableFuture;",
            at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerChunkCache;getVisibleChunkIfPresent(J)Lnet/minecraft/server/level/ChunkHolder;"),
            require=2,allow=2)
    private ChunkHolder hg$observeOriginalFactoryHolder(ServerChunkCache cache,long key,Operation<ChunkHolder> original){
        ChunkHolder value=original.call(cache,key);
        JourneyMovementChunkObservation.holderReturned(cache,key,value,true);return value;
    }

    @WrapOperation(method="getChunkFutureMainThread(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Ljava/util/concurrent/CompletableFuture;",
            at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ChunkHolder;scheduleChunkGenerationTask(Lnet/minecraft/world/level/chunk/status/ChunkStatus;Lnet/minecraft/server/level/ChunkMap;)Ljava/util/concurrent/CompletableFuture;"),
            require=1,allow=1)
    private CompletableFuture<ChunkResult<ChunkAccess>> hg$observeOriginalSchedule(ChunkHolder holder,ChunkStatus status,ChunkMap map,
            Operation<CompletableFuture<ChunkResult<ChunkAccess>>> original){
        var scope=JourneyMovementChunkObservation.beforeSchedule(holder,status,map);
        boolean returned=false;CompletableFuture<ChunkResult<ChunkAccess>> value=null;
        try{value=original.call(holder,status,map);returned=true;return value;}
        finally{JourneyMovementChunkObservation.afterSchedule(scope,returned,value);}
    }

    @Inject(method="getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;",
            at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerChunkCache$MainThreadExecutor;managedBlock(Ljava/util/function/BooleanSupplier;)V",shift=At.Shift.BEFORE),
            require=1,allow=1)
    private void hg$maskOriginalWait(int x,int z,ChunkStatus status,boolean create,CallbackInfoReturnable<ChunkAccess> ci,
            @Local(ordinal=0) CompletableFuture<ChunkResult<ChunkAccess>> actualFuture){
        JourneyMovementChunkObservation.beforeWait((ServerChunkCache)(Object)this,actualFuture);
    }

    @Inject(method="getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;",
            at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerChunkCache$MainThreadExecutor;managedBlock(Ljava/util/function/BooleanSupplier;)V",shift=At.Shift.AFTER),
            require=1,allow=1)
    private void hg$restoreAfterOriginalWait(int x,int z,ChunkStatus status,boolean create,CallbackInfoReturnable<ChunkAccess> ci){
        JourneyMovementChunkObservation.afterWait((ServerChunkCache)(Object)this);
    }

    @WrapOperation(method="getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;",
            at=@At(value="INVOKE",target="Ljava/util/concurrent/CompletableFuture;join()Ljava/lang/Object;"),require=2,allow=2)
    private Object hg$observeOriginalJoin(CompletableFuture<?> future,Operation<Object> original){
        var scope=JourneyMovementChunkObservation.beforeJoin(future);boolean returned=false;Object value=null;
        try{value=original.call(future);returned=true;return value;}
        finally{JourneyMovementChunkObservation.afterJoin(scope,returned,value);}
    }
}
