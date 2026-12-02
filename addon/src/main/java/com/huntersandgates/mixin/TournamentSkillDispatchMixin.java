package com.huntersandgates.mixin;

import com.huntersandgates.tournament.TournamentSuppression;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.procedures.UseSkillOnKeyPressedProcedure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The native dispatcher has built-in branches before the contributed-ability registry. */
@Mixin(value = UseSkillOnKeyPressedProcedure.class, remap = false)
public abstract class TournamentSkillDispatchMixin {
    @Inject(method = "execute", at = @At("HEAD"), cancellable = true)
    private static void huntersgates$tournamentNativeDispatch(LevelAccessor level, double x, double y, double z,
                                                            Entity actor, CallbackInfo callback) {
        if (actor == null || actor.level().isClientSide || !TournamentSuppression.limited(actor)) return;
        var nativeState = actor.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null);
        String selected = nativeState == null || nativeState.isEmpty() ? null : nativeState.get().PselectedPower;
        if (!TournamentSuppression.allowsNativeSkill(actor, selected)) {
            TournamentSuppression.refusedNativeSkill(actor);
            callback.cancel();
        }
    }
}
