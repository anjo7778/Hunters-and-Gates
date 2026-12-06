package com.huntersandgates.test.mixin;

import com.huntersandgates.families.spirit_arsenal.gametest.ArsenalPlayerLifecycleObservation;
import net.minecraft.gametest.framework.GameTestInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Exact held-test fallback releases only observer state after the original finish method returns. */
@Mixin(GameTestInfo.class)
public abstract class ArsenalPlayerTestFinishObservationMixin {
    @Inject(method="finish()V",at=@At("RETURN"),require=1,allow=1)
    private void huntersgates$arsenalTestFinished(CallbackInfo callback){
        try{ArsenalPlayerLifecycleObservation.testFinished((GameTestInfo)(Object)this);}catch(Throwable ignored){}
    }
}
