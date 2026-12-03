package com.huntersandgates.mixin;

import com.huntersandgates.families.sans.SansNativeStagger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import yesman.epicfight.api.animation.AnimationPlayer;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

/** Preserve native playback and state computation; change only an admitted stagger's timestep. */
@Pseudo @Mixin(targets="yesman.epicfight.api.animation.AnimationPlayer",remap=false)
abstract class SansNativeStaggerMixin {
    @ModifyConstant(method="tick",constant=@Constant(floatValue=.05f))
    private float huntersgates$nativeStaggerStep(float original,LivingEntityPatch<?> patch){
        return SansNativeStagger.tickStep(original,patch,(AnimationPlayer)(Object)this);
    }
}
