package com.huntersandgates.society.mixin;

import com.huntersandgates.society.life.LifeFamilyService;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.data.HunterSocietySavedData", remap = false)
public abstract class LifeFamilyRegistrationMixin {
    @Inject(method = "putHunterProfile", at = @At("RETURN"))
    private void huntersgates$familyRegistered(SocietyHunterProfile profile, CallbackInfo callback) {
        LifeFamilyService.nativeRegistered((HunterSocietySavedData) (Object) this, profile);
    }
}
