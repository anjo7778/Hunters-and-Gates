package com.huntersandgates.society.mixin;

import com.huntersandgates.society.NativeDivineHealthEvidence;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Read-only native write observations; does not alter any healing, cancellation or damage result. */
@Mixin(LivingEntity.class)
public abstract class NativeDivineHealthMixin {
    @WrapMethod(method = "setHealth")
    private void huntersgates$consumeDivineWound(float health, Operation<Void> original) {
        var entity = (LivingEntity) (Object) this; float before = entity.getHealth();
        original.call(health); NativeDivineHealthEvidence.healthChanged(entity, before, entity.getHealth());
    }
    @WrapMethod(method = "heal")
    private void huntersgates$divineHealingDepth(float amount, Operation<Void> original) {
        var entity = (LivingEntity) (Object) this; boolean tracked = NativeDivineHealthEvidence.enterHeal(entity);
        try { original.call(amount); } finally { NativeDivineHealthEvidence.leaveHeal(entity, tracked); }
    }
    @WrapOperation(method = "heal", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V"))
    private void huntersgates$actualDivineHealing(LivingEntity entity, float health, Operation<Void> original) {
        var write = NativeDivineHealthEvidence.beforeHealWrite(entity);
        original.call(entity, health); NativeDivineHealthEvidence.afterHealWrite(write);
    }
    @WrapOperation(method = "actuallyHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V"))
    private void huntersgates$actualDivineDamage(LivingEntity entity, float health, Operation<Void> original, DamageSource source, float amount) {
        float before = entity.getHealth(); original.call(entity, health);
        NativeDivineHealthEvidence.nativeDamage(entity, source, before, entity.getHealth());
    }
}
