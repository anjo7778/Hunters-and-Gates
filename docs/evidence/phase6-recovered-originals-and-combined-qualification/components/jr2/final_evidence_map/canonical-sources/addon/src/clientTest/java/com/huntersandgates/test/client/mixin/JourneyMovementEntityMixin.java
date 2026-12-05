package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.JourneyMovementChunkObservation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Observe only the existing, short-circuit-guarded target-chunk request. */
@Mixin(Entity.class)
public abstract class JourneyMovementEntityMixin {
    @WrapOperation(method="setPosRaw(DDD)V",
            at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getChunk(II)Lnet/minecraft/world/level/chunk/LevelChunk;"),
            require=1,allow=1)
    private LevelChunk hg$observeOriginalPositionChunk(Level level,int x,int z,Operation<LevelChunk> original,
            double targetX,double targetY,double targetZ){
        var scope=JourneyMovementChunkObservation.beginPosition((Entity)(Object)this,level,x,z,targetX,targetY,targetZ);
        boolean returned=false;
        try{LevelChunk value=original.call(level,x,z);returned=true;return value;}
        finally{JourneyMovementChunkObservation.endPosition(scope,returned);}
    }
}
