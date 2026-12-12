package com.huntersandgates.families.sans.clienttest.mixin;

import com.huntersandgates.monarch.input.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observe only the actual existing session's original receive return value. */
@Mixin(value=MonarchInputSession.class,remap=false)
public abstract class NativeSansUtilitySessionObservationMixin {
    @Inject(method="receive",at=@At("RETURN"),remap=false,require=1)
    private void huntersgatesTest$received(MonarchInputCommand input,long tick,CallbackInfoReturnable<Boolean> ci){
        com.huntersandgates.test.client.SansOriginalInputTrace.receive(this,input,tick,ci.getReturnValue());
        com.huntersandgates.test.client.SansLevitationClientProof.observeOriginalUtilitySession(this,input,tick,ci.getReturnValue());
    }
}
