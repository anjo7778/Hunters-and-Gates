package com.huntersandgates.society.mixin;

import com.huntersandgates.society.life.LifeService;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** New noncombat careers cannot be recruited into a native raid/public contract. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.data.SocietyHunterProfile", remap = false)
public abstract class LifeCareerMixin {
    @Inject(method = "isAvailable()Z", at = @At("RETURN"), cancellable = true)
    private void huntersgates$careerAvailability(CallbackInfoReturnable<Boolean> callback) {
        var profile=(SocietyHunterProfile)(Object)this;
        if (callback.getReturnValueZ() && !LifeService.permitsCombat(profile)
                &&!com.huntersandgates.immersion.NativeMiningWork.miningCandidate(profile))
            callback.setReturnValue(false);
    }

    @Inject(method = "isAvailableForPublicContract(J)Z", at = @At("RETURN"), cancellable = true)
    private void huntersgates$careerPublicContract(long gameTime, CallbackInfoReturnable<Boolean> callback) {
        if (callback.getReturnValueZ() && !LifeService.permitsCombat((SocietyHunterProfile) (Object) this))
            callback.setReturnValue(false);
    }
}
