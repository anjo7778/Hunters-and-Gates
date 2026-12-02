package com.huntersandgates.society.mixin;

import com.huntersandgates.tournament.TournamentService;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.combat.HunterThreatRules", remap = false)
public abstract class TournamentThreatMixin {
    @Inject(method = "isHostile", at = @At("HEAD"), cancellable = true)
    private static void huntersgates$opponent(HunterEntity hunter, LivingEntity target, CallbackInfoReturnable<Boolean> callback) {
        if (TournamentService.opponents(hunter, target)) callback.setReturnValue(true);
        else if (TournamentService.protectedEntity(hunter) || TournamentService.protectedEntity(target)) callback.setReturnValue(false);
    }
    @Inject(method = "mayTargetSocietyHunter", at = @At("HEAD"), cancellable = true)
    private static void huntersgates$target(LivingEntity actor, HunterEntity hunter, CallbackInfoReturnable<Boolean> callback) {
        if (TournamentService.opponents(actor, hunter)) callback.setReturnValue(true);
        else if (TournamentService.protectedEntity(actor) || TournamentService.protectedEntity(hunter)) callback.setReturnValue(false);
    }
}
