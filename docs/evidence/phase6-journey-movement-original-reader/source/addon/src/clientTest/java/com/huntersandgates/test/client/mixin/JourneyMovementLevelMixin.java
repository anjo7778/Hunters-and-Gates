package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.JourneyMovementChunkObservation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkSource;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Level.class)
public abstract class JourneyMovementLevelMixin {
    @WrapOperation(method="getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;",
            at=@At(value="INVOKE",target="Lnet/minecraft/world/level/chunk/ChunkSource;getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;"),
            require=1,allow=1)
    private ChunkAccess hg$observeOriginalSourceRequest(ChunkSource source,int x,int z,ChunkStatus status,boolean create,
            Operation<ChunkAccess> original){
        var scope=JourneyMovementChunkObservation.beginSource((Level)(Object)this,source,x,z,status,create);
        boolean returned=false;ChunkAccess value=null;
        try{value=original.call(source,x,z,status,create);returned=true;return value;}
        finally{JourneyMovementChunkObservation.endSource(scope,returned,value);}
    }
}
