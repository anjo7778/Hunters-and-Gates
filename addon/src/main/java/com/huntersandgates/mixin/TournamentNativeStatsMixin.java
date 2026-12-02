package com.huntersandgates.mixin;

import com.huntersandgates.tournament.TournamentSuppression;
import net.minecraft.world.entity.Entity;
import net.solocraft.util.TemporaryStatBonusManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Suppresses effective combat values without modifying native rank or permanent statistics. */
@Mixin(value = TemporaryStatBonusManager.class, remap = false)
public abstract class TournamentNativeStatsMixin {
    @Inject(method = "effectiveValue", at = @At("RETURN"), cancellable = true)
    private static void huntersgates$tournamentStats(Entity actor, TemporaryStatBonusManager.Stat stat,
                                                    CallbackInfoReturnable<Double> callback) {
        if (TournamentSuppression.limited(actor))
            callback.setReturnValue(TournamentSuppression.limitNativeStat(actor, callback.getReturnValue()));
    }
}
