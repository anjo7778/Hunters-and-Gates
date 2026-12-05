package com.huntersandgates.society.mixin;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.tournament.NativeSparringEvidence;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;

/** Optional Society observation; typed effects, damage admission and all return values remain original. */
@Mixin(value = PowerTargets.class, remap = false)
public abstract class NativeSparringHitMixin {
    @WrapMethod(method = "hit(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;FLcom/huntersandgates/platform/PowerCatalog$Step;Lcom/huntersandgates/platform/PowerEngine$StepLease;)Z")
    private static boolean huntersgates$observePaidSparring(LivingEntity actor, LivingEntity target, float amount,
            PowerCatalog.Step step, PowerEngine.StepLease lease, Operation<Boolean> original) {
        var observation = NativeSparringEvidence.beforeHit(actor, target, step, lease); boolean accepted = false;
        try { accepted = original.call(actor, target, amount, step, lease); return accepted; }
        finally { NativeSparringEvidence.afterHit(observation, accepted); }
    }
}
