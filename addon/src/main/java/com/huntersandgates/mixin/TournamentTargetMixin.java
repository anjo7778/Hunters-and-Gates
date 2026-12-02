package com.huntersandgates.mixin;

import com.huntersandgates.tournament.TournamentService;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The consented active pair may spar without changing persistent guild/party/hostility relationships. */
@Mixin(targets = "net.solocraft.util.MageCombatHelper", remap = false)
public abstract class TournamentTargetMixin {
    @Inject(method = "isValidTarget", at = @At("HEAD"), cancellable = true)
    private static void huntersgates$tournamentTarget(Entity actor, Entity target, CallbackInfoReturnable<Boolean> callback) {
        if (TournamentService.opponents(actor, target)) callback.setReturnValue(true);
        else if (TournamentService.protectedEntity(actor) || TournamentService.protectedEntity(target)) callback.setReturnValue(false);
    }
    @Inject(method = "areAllied", at = @At("HEAD"), cancellable = true)
    private static void huntersgates$tournamentAlly(Entity actor, Entity target, CallbackInfoReturnable<Boolean> callback) {
        if (TournamentService.opponents(actor, target)) callback.setReturnValue(false);
    }
}
