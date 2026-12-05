package com.huntersandgates.society.mixin;

import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.huntersandgates.society.NativePowerStorage;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Preserves identity and queues registration until native initialization completes. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.data.HunterSocietySavedData", remap = false)
public abstract class HunterSocietySavedDataMixin {
    @Inject(
            method = "putHunterProfile(Lcom/nexshey/huntersociety/data/SocietyHunterProfile;)V",
            at = @At("HEAD"))
    private void huntersgates$preserveExistingIdentity(SocietyHunterProfile incoming, CallbackInfo callback) {
        if (incoming != null && incoming.hunterId != null) {
            HunterSocietySavedData owner = (HunterSocietySavedData) (Object) this;
            SocietyHunterProfile existing = owner.getHunterProfile(incoming.hunterId);
            if (existing != null && existing != incoming) {
                NativeSocietyGrowthBridge.preserveIdentity(existing, incoming);
                NativePowerStorage.preserveIdentity(existing, incoming);
                com.huntersandgates.society.NativeNpcSystemStorage.preserveIdentity(existing, incoming);
            }
        }
    }

    @Inject(
            method = "putHunterProfile(Lcom/nexshey/huntersociety/data/SocietyHunterProfile;)V",
            at = @At("RETURN"))
    private void huntersgates$queueProfile(SocietyHunterProfile profile, CallbackInfo callback) {
        if (profile != null) {
            NativeSocietyGrowthBridge.noteRegistered(profile);
            com.huntersandgates.society.life.NativePhysiologyBridge.registered((HunterSocietySavedData) (Object) this, profile);
        }
    }
}
