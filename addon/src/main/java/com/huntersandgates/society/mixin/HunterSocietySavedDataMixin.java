package com.huntersandgates.society.mixin;

import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.huntersandgates.society.NativePowerStorage;
import com.huntersandgates.society.life.HunterMortality;
import com.nexshey.huntersociety.data.HunterLifeStatus;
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
            at = @At("HEAD"), cancellable = true)
    private void huntersgates$preserveExistingIdentity(SocietyHunterProfile incoming, CallbackInfo callback) {
        if (incoming != null && incoming.hunterId != null) {
            HunterSocietySavedData owner = (HunterSocietySavedData) (Object) this;
            SocietyHunterProfile existing = owner.getHunterProfile(incoming.hunterId);
            if (HunterMortality.blocksReplacement(owner, existing, incoming)) {
                callback.cancel();
                return;
            }
            if (existing != null && existing != incoming) {
                NativeSocietyGrowthBridge.preserveIdentity(existing, incoming);
                NativePowerStorage.preserveIdentity(existing, incoming);
                com.huntersandgates.monster.intelligence.hunter.NativeHunterKnowledgeStorage.preserveIdentity(existing,incoming);
            }
        }
    }

    @Inject(
            method = "putHunterProfile(Lcom/nexshey/huntersociety/data/SocietyHunterProfile;)V",
            at = @At("RETURN"))
    private void huntersgates$queueProfile(SocietyHunterProfile profile, CallbackInfo callback) {
        if (profile != null) {
            if (profile.status == HunterLifeStatus.DEAD) {
                HunterMortality.remember((HunterSocietySavedData)(Object)this, profile);
                return;
            }
            NativeSocietyGrowthBridge.noteRegistered(profile);
        }
    }
}
