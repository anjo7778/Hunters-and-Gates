package com.huntersandgates.families.sans.clienttest.mixin;

import com.huntersandgates.appearance.SansEyeStateNetwork;
import com.huntersandgates.client.appearance.ClientEyeCues;
import com.huntersandgates.families.sans.clienttest.SansEyeClientProbe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Passive receipt from the unchanged production decoded-packet handler. */
@Mixin(value=ClientEyeCues.class,remap=false)
public abstract class SansEyeWireObservationMixin {
    @Inject(method="receive",at=@At("RETURN"))
    private static void huntersgates$observeEyeState(SansEyeStateNetwork.State state,CallbackInfo ci){
        SansEyeClientProbe.received(state);
    }
}
