package com.huntersandgates.test.city.mixin;

import com.huntersandgates.test.city.NativeRegionalFoodProof;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Read-only accounting while the explicit fixture calls original endpoint
 * and road observers. Even an unavailable lookup consumes its scene budget.
 * This injection cannot alter a chunk, request a load or replace a result. */
@Mixin(ServerChunkCache.class)
public abstract class NativeRegionalChunkObservationMixin {
    @Shadow @Final public ServerLevel level;
    @Inject(method="getChunkNow",at=@At("HEAD"),require=1)
    private void hg$observeNativeProbe(int x,int z,CallbackInfoReturnable<LevelChunk> callback){
        NativeRegionalFoodProof.observeOriginalChunkQuery(level,x,z);
    }
}
