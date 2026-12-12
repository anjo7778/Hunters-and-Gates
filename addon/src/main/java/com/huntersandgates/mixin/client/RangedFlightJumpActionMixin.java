package com.huntersandgates.mixin.client;

import com.huntersandgates.families.sans.client.ranged.RangedFlightInputClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import yesman.epicfight.api.client.input.InputManager;
import yesman.epicfight.api.client.input.action.InputAction;
import yesman.epicfight.api.client.input.action.MinecraftInputAction;

/** A paid personal Sans source consumes the shared jump/ascent action before
 * Epic Fight can spend it a second time. Existing native actions and their
 * server locks are untouched. All other input passes through unchanged. */
@Mixin(value=InputManager.class,remap=false)
abstract class RangedFlightJumpActionMixin {
    @Inject(method="isActionActive(Lyesman/epicfight/api/client/input/action/InputAction;)Z",at=@At("HEAD"),cancellable=true,require=1,expect=1,allow=1)
    private static void huntersgates$paidAscentOwnsJump(InputAction action,CallbackInfoReturnable<Boolean> result){
        if(action==MinecraftInputAction.JUMP&&RangedFlightInputClient.ownsJumpInput())result.setReturnValue(false);
    }
}
