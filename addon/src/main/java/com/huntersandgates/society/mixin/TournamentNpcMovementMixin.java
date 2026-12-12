package com.huntersandgates.society.mixin;

import com.huntersandgates.tournament.TournamentService;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Preserve native footwork for the exact live tournament pair. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.combat.HunterCombatMovementManager", remap = false)
public abstract class TournamentNpcMovementMixin {
    // The pinned movement owner independently rejects managed targets before
    // considering its normal approach/spacing/retreat logic. The combat-skill
    // adapter alone cannot open this separate native movement decision.
    @ModifyExpressionValue(method = "tick(Lnet/solocraft/entity/HunterEntity;)V",
            at = @At(value = "INVOKE", target = "Lcom/nexshey/huntersociety/presence/HunterPresenceManager;"
                    + "isSocietyCombatant(Lnet/minecraft/world/entity/Entity;)Z", ordinal = 1), require = 1)
    private static boolean huntersgates$retainDrawnOpponent(boolean managedTarget, HunterEntity actor) {
        // Ordinal zero still authenticates the native actor. Outside the exact
        // active pair, including after departure, every original gate remains.
        return managedTarget && !TournamentService.opponents(actor, actor.getTarget());
    }
}
