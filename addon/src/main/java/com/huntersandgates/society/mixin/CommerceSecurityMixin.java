package com.huntersandgates.society.mixin;

import com.huntersandgates.society.commerce.CommerceService;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** One paid reservation excludes overlapping native recruitment, raids and travel assignments. */
@Pseudo
@Mixin(targets="com.nexshey.huntersociety.data.SocietyHunterProfile",remap=false)
public abstract class CommerceSecurityMixin {
    @Inject(method={"isAvailable()Z","isOperationallyIdle()Z"},at=@At("HEAD"),cancellable=true)
    private void huntersgates$reservedSecurity(CallbackInfoReturnable<Boolean> callback) {
        if(CommerceService.securityReserved(((SocietyHunterProfile)(Object)this).hunterId))callback.setReturnValue(false);
    }
    @Inject(method="isAvailableForPublicContract(J)Z",at=@At("HEAD"),cancellable=true)
    private void huntersgates$reservedPublicContract(long now,CallbackInfoReturnable<Boolean> callback) {
        if(CommerceService.securityReserved(((SocietyHunterProfile)(Object)this).hunterId))callback.setReturnValue(false);
    }
}
