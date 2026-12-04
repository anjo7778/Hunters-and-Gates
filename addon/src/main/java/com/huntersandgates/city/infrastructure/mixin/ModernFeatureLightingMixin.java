package com.huntersandgates.city.infrastructure.mixin;

import com.huntersandgates.city.infrastructure.ModernFeatureLighting;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.lighting.LevelLightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WorldGenRegion.class)
public abstract class ModernFeatureLightingMixin {
    @Inject(method="getLightEngine",at=@At("HEAD"),cancellable=true,require=1)
    private void huntersgates$nativeFeatureStageLight(CallbackInfoReturnable<LevelLightEngine> callback){
        var light=ModernFeatureLighting.current(((WorldGenRegion)(Object)this).getLevel());
        if(light!=null)callback.setReturnValue(light);
    }
}
