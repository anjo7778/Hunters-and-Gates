package com.huntersandgates.society.mixin;

import com.huntersandgates.evolution.faction.NativeFactionConflicts;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.combat.HunterCombatAIManager", remap = false)
public abstract class FactionNativeAiMixin {
    @Inject(method = "tickEntity(Lnet/solocraft/entity/HunterEntity;)V", at = @At("HEAD"), require = 1)
    private static void huntersgates$considerActualEncounter(HunterEntity actor, CallbackInfo callback) {
        NativeFactionConflicts.consider(actor);
    }
    @ModifyExpressionValue(method = "tickEntity(Lnet/solocraft/entity/HunterEntity;)V",
            at = @At(value = "INVOKE", target = "Lcom/nexshey/huntersociety/presence/HunterPresenceManager;"
                    + "isSocietyCombatant(Lnet/minecraft/world/entity/Entity;)Z", ordinal = 1), require = 1)
    private static boolean huntersgates$retainActualOpponent(boolean managedTarget, HunterEntity actor) {
        // Ordinal zero still validates the actor. All native range, fatigue,
        // visibility, tactics, skill choice and resource payments still run.
        return managedTarget && !NativeFactionConflicts.opponents(actor, actor.getTarget());
    }
}
