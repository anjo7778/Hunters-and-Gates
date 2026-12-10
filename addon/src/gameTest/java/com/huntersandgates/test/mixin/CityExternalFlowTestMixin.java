package com.huntersandgates.test.mixin;

import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.test.CityExternalFlowObservation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Observe the original post-mutation changed notification without cancelling it. */
@Mixin(value=CityLifeState.class,remap=false)
public abstract class CityExternalFlowTestMixin {
    @Inject(method="changed",at=@At("HEAD"),require=1,remap=false)
    private void huntersgates$observeOriginalFlow(CallbackInfo ci){
        CityExternalFlowObservation.changed((CityLifeState)(Object)this);
    }
}
