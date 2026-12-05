package com.huntersandgates.society.mixin;

import com.huntersandgates.immersion.MedicalSupportEvidence;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Observes native health writes without altering damage, healing, cancellation or resources. */
@Mixin(LivingEntity.class)
public abstract class MedicalSupportHealthMixin {
    @WrapMethod(method = "setHealth")
    private void huntersgates$healthChanged(float health, Operation<Void> original) {
        var entity = (LivingEntity) (Object) this;
        float before = entity.getHealth();
        original.call(health);
        MedicalSupportEvidence.healthChanged(entity, before, entity.getHealth());
    }
    @WrapMethod(method = "heal")
    private void huntersgates$nativeHealing(float amount, Operation<Void> original) {
        var entity = (LivingEntity) (Object) this;
        boolean tracked = MedicalSupportEvidence.enterNativeHeal(entity);
        try { original.call(amount); }
        finally { MedicalSupportEvidence.leaveNativeHeal(entity, tracked); }
    }
    @WrapOperation(method = "heal", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V"))
    private void huntersgates$actualRecovery(LivingEntity entity, float health, Operation<Void> original) {
        var write = MedicalSupportEvidence.beforeNativeHealWrite(entity);
        original.call(entity, health);
        MedicalSupportEvidence.afterNativeHealWrite(write);
    }
    @WrapOperation(method = "actuallyHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V"))
    private void huntersgates$actualWound(LivingEntity entity, float health, Operation<Void> original, DamageSource source, float amount) {
        float before = entity.getHealth();
        original.call(entity, health);
        MedicalSupportEvidence.nativeDamage(entity, source, before, entity.getHealth());
    }
}
