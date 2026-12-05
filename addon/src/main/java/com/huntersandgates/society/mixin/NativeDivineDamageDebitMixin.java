package com.huntersandgates.society.mixin;

import com.huntersandgates.society.NativeDivineAllyWard;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** All original incoming cancellation and armor handlers have returned before this conserved debit. */
@Mixin(value = CommonHooks.class, remap = false)
public abstract class NativeDivineDamageDebitMixin {
    @ModifyReturnValue(method = "onLivingDamagePre", at = @At("RETURN"))
    private static float huntersgates$paidAllyWard(float remaining, LivingEntity target, DamageContainer damage) {
        return NativeDivineAllyWard.debit(target, damage, remaining);
    }
}
