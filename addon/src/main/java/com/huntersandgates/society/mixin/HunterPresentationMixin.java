package com.huntersandgates.society.mixin;

import com.huntersandgates.society.NativeSocietyPresentationBridge;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Native appearance still owns names/skins; the appended registration is display-only. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.presence.HunterPresenceManager", remap = false)
public abstract class HunterPresentationMixin {
    @Inject(method = "applyVisualIdentity(Lnet/solocraft/entity/HunterEntity;"
            + "Lcom/nexshey/huntersociety/data/SocietyHunterProfile;)V", at = @At("TAIL"))
    private static void huntersgates$showRegisteredRank(HunterEntity hunter, SocietyHunterProfile profile,
                                                       CallbackInfo callback) {
        NativeSocietyPresentationBridge.refreshNameplate(hunter, profile);
    }
}
