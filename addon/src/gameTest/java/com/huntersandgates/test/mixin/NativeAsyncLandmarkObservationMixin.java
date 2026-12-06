package com.huntersandgates.test.mixin;

import com.huntersandgates.city.infrastructure.NativeLandmarkChunks;
import com.huntersandgates.test.NativeAsyncReadinessObservation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=NativeLandmarkChunks.class,remap=false)
public abstract class NativeAsyncLandmarkObservationMixin {
    @Inject(method="ready(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;)Z",at=@At("RETURN"),require=1)
    private static void huntersgates$ready(ServerLevel level,BlockPos position,CallbackInfoReturnable<Boolean> result){
        NativeAsyncReadinessObservation.landmarkReady(level,position,result.getReturnValue());
    }
}
