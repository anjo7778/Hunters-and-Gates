package com.huntersandgates.transport.service.mixin;

import com.huntersandgates.transport.service.RailInfrastructureServer;
import org.mtr.core.data.Siding;
import org.mtr.core.data.Vehicle;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The original native departure and physics run after admission. */
@Mixin(value=Vehicle.class,remap=false)
public abstract class MtrTrainDepartureMixin {
    @Shadow @Final private Siding siding;
    @Inject(method="startUp(JJ)V",at=@At("HEAD"),cancellable=true)
    private void huntersgates$singleTrack(long index,long departure,CallbackInfo callback){
        if(!RailInfrastructureServer.allowNativeDeparture((Vehicle)(Object)this,siding))callback.cancel();
    }
    @Inject(method="startUp(JJ)V",at=@At("RETURN"))
    private void huntersgates$nativeStarted(long index,long departure,CallbackInfo callback){
        RailInfrastructureServer.nativeDepartureStarted((Vehicle)(Object)this,siding);
    }
}
