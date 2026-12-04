package com.huntersandgates.society.mixin;

import com.huntersandgates.evolution.faction.NativeFactionConflicts;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Extend only the pinned assumption that every native Hunter is neutral to every peer. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.combat.HunterThreatRules", remap = false)
public abstract class FactionThreatMixin {
    @Inject(method = "isHostile(Lnet/solocraft/entity/HunterEntity;Lnet/minecraft/world/entity/LivingEntity;)Z",
            at = @At("RETURN"), cancellable = true, require = 1)
    private static void huntersgates$actualConflict(HunterEntity actor, LivingEntity target, CallbackInfoReturnable<Boolean> callback) {
        if (!callback.getReturnValueZ() && NativeFactionConflicts.opponents(actor, target)) callback.setReturnValue(true);
    }
    @Inject(method = "mayTargetSocietyHunter(Lnet/minecraft/world/entity/LivingEntity;Lnet/solocraft/entity/HunterEntity;)Z",
            at = @At("RETURN"), cancellable = true, require = 1)
    private static void huntersgates$actualDefense(LivingEntity actor, HunterEntity target, CallbackInfoReturnable<Boolean> callback) {
        if (!callback.getReturnValueZ() && NativeFactionConflicts.opponents(actor, target)) callback.setReturnValue(true);
    }
}
