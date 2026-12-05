package com.huntersandgates.society.mixin;

import com.huntersandgates.tournament.NativeSparringEvidence;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Observe only the native HP write after armor, absorption and cancellation; no health value is changed. */
@Mixin(LivingEntity.class)
public abstract class NativeSparringDamageMixin {
    @WrapOperation(method = "actuallyHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V"), require = 1, allow = 1)
    private void huntersgates$actualSparringHp(LivingEntity target, float health, Operation<Void> original,
                                             DamageSource source, float amount) {
        float before = target.getHealth(); original.call(target, health);
        NativeSparringEvidence.nativeDamage(target, source, before, target.getHealth());
    }
}
