package com.huntersandgates.families.sans.clienttest.mixin;

import com.huntersandgates.families.sans.ColossusMenuNetwork;
import com.huntersandgates.families.sans.client.ColossusMenuClient;
import com.huntersandgates.families.sans.clienttest.ColossusMenuClientProbe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Passive observation before the unchanged production handler processes a decoded server reply. */
@Mixin(value=ColossusMenuClient.class,remap=false)
public abstract class ColossusMenuReceiptMixin {
    @Inject(method="receive",at=@At("HEAD"))
    private static void huntersgates$observeMenuReply(ColossusMenuNetwork.State state,CallbackInfo ci){
        ColossusMenuClientProbe.observe(state);
    }
}
