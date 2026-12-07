package com.huntersandgates.families.sans.clienttest.mixin;

import com.huntersandgates.appearance.SansEyeStateNetwork;
import com.huntersandgates.appearance.SansEyePulse;
import com.huntersandgates.client.appearance.ClientEyeCues;
import com.huntersandgates.families.sans.clienttest.SansEyeClientProbe;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Passive receipt from the unchanged production decoded-packet handler. */
@Mixin(value=ClientEyeCues.class,remap=false)
public abstract class SansEyeWireObservationMixin {
    @Inject(method="receive",at=@At("RETURN"))
    private static void huntersgates$observeEyeState(SansEyeStateNetwork.State state,CallbackInfo ci){
        SansEyeClientProbe.received(state);
    }
    @Inject(method="current(Lnet/minecraft/client/player/AbstractClientPlayer;)Lcom/huntersandgates/appearance/SansEyePulse$Cue;",at=@At("RETURN"))
    private static void huntersgates$observeActualEyeCue(AbstractClientPlayer player,CallbackInfoReturnable<SansEyePulse.Cue> ci){
        SansEyeClientProbe.returnedCue(player,ci.getReturnValue());
        SansEyeClientProbe.actualCueReturn(player,ci.getReturnValue());
    }
}
