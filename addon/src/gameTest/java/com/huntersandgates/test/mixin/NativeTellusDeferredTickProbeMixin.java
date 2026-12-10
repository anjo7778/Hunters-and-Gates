package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeTellusDeferredObservation;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Passive entry observation only; the original Tellus callback remains the sole caller. */
@Pseudo
@Mixin(targets="com.yucareux.tellus.worldgen.EarthChunkGenerator",remap=false)
public abstract class NativeTellusDeferredTickProbeMixin {
    @Inject(method="processDeferredChunkDetailTick",at=@At("HEAD"),require=1)
    private void hg$observeOriginalTick(ServerLevel level,CallbackInfo ci){
        NativeTellusDeferredObservation.observe(level,this);
    }
}
