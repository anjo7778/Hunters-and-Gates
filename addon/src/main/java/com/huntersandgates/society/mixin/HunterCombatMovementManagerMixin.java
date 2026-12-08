package com.huntersandgates.society.mixin;

import com.huntersandgates.society.NativeSocietyPowerBridge;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Offer the trial's alternate hostile before the original movement owner reads its target. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.combat.HunterCombatMovementManager", remap = false)
public abstract class HunterCombatMovementManagerMixin {
    @Inject(method = "tick(Lnet/solocraft/entity/HunterEntity;)V", at = @At("HEAD"), require = 1)
    private static void huntersgates$offerVoidTrialPursuit(HunterEntity hunter, CallbackInfo callback) {
        NativeSocietyPowerBridge.offerVoidTrialPursuit(hunter);
    }
}
