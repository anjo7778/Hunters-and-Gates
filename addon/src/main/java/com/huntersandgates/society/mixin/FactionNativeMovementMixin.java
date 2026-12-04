package com.huntersandgates.society.mixin;

import com.huntersandgates.evolution.faction.NativeFactionConflicts;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Native tactical movement retains its normal range, fatigue and retreat decisions. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.combat.HunterCombatMovementManager", remap = false)
public abstract class FactionNativeMovementMixin {
    @ModifyExpressionValue(method = "tick(Lnet/solocraft/entity/HunterEntity;)V",
            at = @At(value = "INVOKE", target = "Lcom/nexshey/huntersociety/presence/HunterPresenceManager;"
                    + "isSocietyCombatant(Lnet/minecraft/world/entity/Entity;)Z", ordinal = 1), require = 1)
    private static boolean huntersgates$retainActualOpponent(boolean managedTarget, HunterEntity actor) {
        // Ordinal zero validates the actor. Only a currently admitted live pair
        // can pass the separate peer-target veto; ordinary withdrawals remain.
        return managedTarget && !NativeFactionConflicts.opponents(actor, actor.getTarget());
    }
}
