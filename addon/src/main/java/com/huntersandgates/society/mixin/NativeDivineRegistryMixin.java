package com.huntersandgates.society.mixin;

import com.huntersandgates.society.NativeDivineEvolutionStorage;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A native replacement of the same identity cannot erase or replace earned terminal provenance. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.data.HunterSocietySavedData", remap = false)
public abstract class NativeDivineRegistryMixin {
    @Inject(method = "putHunterProfile(Lcom/nexshey/huntersociety/data/SocietyHunterProfile;)V", at = @At("HEAD"))
    private void huntersgates$preserveDivine(SocietyHunterProfile incoming, CallbackInfo callback) {
        if (incoming == null || incoming.hunterId == null) return;
        var existing = ((HunterSocietySavedData) (Object) this).getHunterProfile(incoming.hunterId);
        if (existing != null && existing != incoming) NativeDivineEvolutionStorage.preserveIdentity(existing, incoming);
    }
}
