package com.huntersandgates.society.mixin;

import com.huntersandgates.evolution.faction.NativeFactionConflicts;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * SLHS 1.0.11: remove only its redundant all-peer veto for a validated pair.
 * Never skip the damage handler: raid/support protection, equipment, defensive
 * reasoning, canonical rules and the original death lifecycle remain native.
 */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.event.HunterSocietyEvents", remap = false)
public abstract class FactionSocietyEventsMixin {
    @ModifyExpressionValue(method = "onIncomingDamage(Lnet/neoforged/neoforge/event/entity/living/LivingIncomingDamageEvent;)V",
            at = @At(value = "INVOKE", target = "Lcom/nexshey/huntersociety/presence/HunterPresenceManager;"
                    + "isSocietyCombatant(Lnet/minecraft/world/entity/Entity;)Z", ordinal = 3), require = 1)
    private static boolean huntersgates$actorPeerVeto(boolean managedSource, LivingIncomingDamageEvent event) {
        return managedSource && !NativeFactionConflicts.authorizedDamage(event.getSource(), event.getEntity());
    }
    @ModifyExpressionValue(method = "onIncomingDamage(Lnet/neoforged/neoforge/event/entity/living/LivingIncomingDamageEvent;)V",
            at = @At(value = "INVOKE", target = "Lcom/nexshey/huntersociety/presence/HunterPresenceManager;"
                    + "isSocietyCombatant(Lnet/minecraft/world/entity/Entity;)Z", ordinal = 4), require = 1)
    private static boolean huntersgates$directPeerVeto(boolean managedSource, LivingIncomingDamageEvent event) {
        return managedSource && !NativeFactionConflicts.authorizedDamage(event.getSource(), event.getEntity());
    }
    @ModifyExpressionValue(method = "onChangeTarget(Lnet/neoforged/neoforge/event/entity/living/LivingChangeTargetEvent;)V",
            at = @At(value = "INVOKE", target = "Lcom/nexshey/huntersociety/presence/HunterPresenceManager;"
                    + "isSocietyCombatant(Lnet/minecraft/world/entity/Entity;)Z", ordinal = 1), require = 1)
    private static boolean huntersgates$targetPeerVeto(boolean managedTarget, LivingChangeTargetEvent event) {
        return managedTarget && !NativeFactionConflicts.opponents(event.getEntity(), event.getNewAboutToBeSetTarget());
    }
}
