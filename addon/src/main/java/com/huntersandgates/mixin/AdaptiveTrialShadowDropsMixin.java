package com.huntersandgates.mixin;

import com.huntersandgates.monster.trial.AdaptiveTrialRewards;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import net.solocraft.procedures.ShadowMonarchXpProcedure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ShadowMonarchXpProcedure.class, remap = false)
public abstract class AdaptiveTrialShadowDropsMixin {
    @WrapOperation(method = "onEntityDeath(Lnet/neoforged/neoforge/event/entity/living/LivingDeathEvent;)V",
            at = @At(value = "INVOKE", target = "Lnet/solocraft/util/ShadowMonarchManager;collectManaStoneDropsFromKill(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;)V", remap = false), remap = false)
    private static void hg$keepCleanupWithoutPracticeLootCollection(Entity shadow, Entity victim, Operation<Void> original) {
        if (!AdaptiveTrialRewards.practiceTarget(victim)) original.call(shadow, victim);
    }
}
