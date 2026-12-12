package com.huntersandgates.mixin.client;

import com.huntersandgates.families.sans.client.ranged.RangedFlightInputClient;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sample the real native input after its tick, before any movement-input
 * listeners. A server-announced paid source routes jump to Sans ascent only. */
@Mixin(LocalPlayer.class)
abstract class RangedFlightAscentInputMixin {
    @Inject(method="aiStep",at=@At(value="INVOKE",target="Lnet/neoforged/neoforge/client/ClientHooks;onMovementInputUpdate(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/client/player/Input;)V",remap=false),require=1,expect=1,allow=1)
    private void huntersgates$routeNativeAscentBeforeJumpListeners(CallbackInfo callback){
        RangedFlightInputClient.captureNativeAscent((LocalPlayer)(Object)this);
    }
}
