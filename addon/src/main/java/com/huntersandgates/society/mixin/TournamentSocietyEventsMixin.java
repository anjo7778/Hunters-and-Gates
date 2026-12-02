package com.huntersandgates.society.mixin;

import com.huntersandgates.tournament.TournamentService;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Skip native civilian-assault handling only for the exact sanctioned pair; the damage event remains live. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.event.HunterSocietyEvents", remap = false)
public abstract class TournamentSocietyEventsMixin {
    @Inject(method = "onIncomingDamage", at = @At("HEAD"), cancellable = true)
    private static void huntersgates$sanctionedDamage(LivingIncomingDamageEvent event, CallbackInfo callback) {
        var actor = TournamentService.damageOwner(event.getSource().getEntity());
        if (actor == null) actor = TournamentService.damageOwner(event.getSource().getDirectEntity());
        if (TournamentService.opponents(actor, event.getEntity())) callback.cancel();
    }
    @Inject(method = "onChangeTarget", at = @At("HEAD"), cancellable = true)
    private static void huntersgates$sanctionedTarget(LivingChangeTargetEvent event, CallbackInfo callback) {
        if (TournamentService.opponents(event.getEntity(), event.getNewAboutToBeSetTarget())) callback.cancel();
    }
}
