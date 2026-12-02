package com.huntersandgates.mixin;

import com.huntersandgates.tournament.TournamentSuppression;
import net.minecraft.world.entity.Entity;
import net.solocraft.util.ManaRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Covers native capacity, including flat bonuses which bypass effective Intelligence. */
@Mixin(value = ManaRules.class, remap = false)
public abstract class TournamentManaMixin {
    @Inject(method = "maximumMana", at = @At("RETURN"), cancellable = true)
    private static void huntersgates$tournamentMana(Entity actor, CallbackInfoReturnable<Double> callback) {
        if (TournamentSuppression.limited(actor))
            callback.setReturnValue(TournamentSuppression.limitManaMaximum(actor, callback.getReturnValue()));
    }
}
