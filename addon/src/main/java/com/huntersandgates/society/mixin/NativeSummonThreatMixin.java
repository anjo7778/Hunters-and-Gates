package com.huntersandgates.society.mixin;

import com.huntersandgates.society.NativeSocietyPowerBridge;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The donor uses this predicate for both selected targets and native skill damage. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.combat.HunterThreatRules", remap = false)
public abstract class NativeSummonThreatMixin {
    @Inject(method = "isHostile", at = @At("HEAD"), cancellable = true)
    private static void huntersgates$ownedAlly(HunterEntity hunter, LivingEntity target,
                                              CallbackInfoReturnable<Boolean> callback) {
        if (NativeSocietyPowerBridge.alliedOwnedSummon(hunter, target)) callback.setReturnValue(false);
    }
}
