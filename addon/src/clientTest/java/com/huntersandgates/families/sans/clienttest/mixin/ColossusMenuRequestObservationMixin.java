package com.huntersandgates.families.sans.clienttest.mixin;

import com.huntersandgates.families.sans.ColossusMenuNetwork;
import com.huntersandgates.families.sans.clienttest.ColossusMenuClientProbe;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Observe actual request arrival on the integrated server; never change admission or replies. */
@Mixin(value=ColossusMenuNetwork.class,remap=false)
public abstract class ColossusMenuRequestObservationMixin {
    @Inject(method="handle",at=@At("HEAD"))
    private static void huntersgates$observeRequest(ColossusMenuNetwork.Request request,IPayloadContext context,CallbackInfo ci){
        if(context.player() instanceof ServerPlayer player)ColossusMenuClientProbe.observeServerRequest(player,request);
    }
}
