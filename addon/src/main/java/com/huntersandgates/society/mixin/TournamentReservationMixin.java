package com.huntersandgates.society.mixin;

import com.huntersandgates.tournament.TournamentService;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.data.SocietyHunterProfile", remap = false)
public abstract class TournamentReservationMixin {
    @Inject(method = {"isAvailable()Z", "isOperationallyIdle()Z"}, at = @At("HEAD"), cancellable = true)
    private void huntersgates$tournamentReserved(CallbackInfoReturnable<Boolean> callback) {
        if (TournamentService.reserved(((SocietyHunterProfile) (Object) this).hunterId)) callback.setReturnValue(false);
    }
    @Inject(method = "isAvailableForPublicContract(J)Z", at = @At("HEAD"), cancellable = true)
    private void huntersgates$tournamentContract(long now, CallbackInfoReturnable<Boolean> callback) {
        if (TournamentService.reserved(((SocietyHunterProfile) (Object) this).hunterId)) callback.setReturnValue(false);
    }
}
