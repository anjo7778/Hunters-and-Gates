package com.huntersandgates.families.sans.clienttest.mixin;

import com.huntersandgates.monarch.input.MonarchInputArbiter;
import com.huntersandgates.test.client.SansOriginalInputTrace;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Original arguments and private state only; no cancellation or redirection. */
@Mixin(value=MonarchInputArbiter.class,remap=false)
public abstract class NativeSansClientInputBoundaryObservationMixin {
    @Inject(method="update",at=@At("HEAD"),remap=false,require=1,expect=1,allow=1)
    private void huntersgatesTest$update(MonarchInputArbiter.Action action,boolean down,long tick,boolean allowed,CallbackInfo ci){
        SansOriginalInputTrace.update(this,action,down,tick,allowed);
    }
    @Inject(method="cancel",at=@At("HEAD"),remap=false,require=1,expect=1,allow=1)
    private void huntersgatesTest$cancel(CallbackInfo ci){SansOriginalInputTrace.cancel(this);}
}
