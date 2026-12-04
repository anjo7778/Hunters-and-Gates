package com.huntersandgates.transport.service.mixin;

import com.huntersandgates.transport.service.NativeTransportClientClock;
import org.mtr.render.MainRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keep native prediction on the same completed game clock as the existing server quantum. */
@Mixin(value=MainRenderer.class,remap=false)
public abstract class MtrClientClockMixin {
    @Inject(method="getMillisElapsed()J",at=@At("HEAD"),cancellable=true)
    private static void huntersgates$nativeClock(CallbackInfoReturnable<Long> callback){
        var elapsed=NativeTransportClientClock.elapsed();
        if(elapsed.isPresent())callback.setReturnValue(elapsed.getAsLong());
    }
}
