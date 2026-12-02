package com.huntersandgates.mixin;

import com.huntersandgates.tournament.TournamentSuppression;
import net.minecraft.world.entity.Entity;
import net.solocraft.api.skill.HunterAbilityRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Covers direct native API callers as well as key-driven casts; deactivation is unaffected. */
@Mixin(value = HunterAbilityRegistry.class, remap = false)
public abstract class TournamentSkillRegistryMixin {
    @Inject(method = "cast", at = @At("HEAD"), cancellable = true)
    private static void huntersgates$tournamentRegisteredCast(Entity actor, String name,
                                                            CallbackInfoReturnable<Boolean> callback) {
        if (actor == null || actor.level().isClientSide || TournamentSuppression.allowsNativeSkill(actor, name)) return;
        TournamentSuppression.refusedNativeSkill(actor);
        callback.setReturnValue(false);
    }
}
