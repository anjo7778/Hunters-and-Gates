package com.huntersandgates.society.mixin;

import com.huntersandgates.families.fire.FireResearchAccess;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Observe the exact native hurt call and original HP write only during a live owned Fire field hit. */
@Mixin(LivingEntity.class)
public abstract class NativeFireResearchDamageMixin {
    @WrapMethod(method = "hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z", require = 1, expect = 1, allow = 1)
    private boolean huntersgates$originalResearchHurt(DamageSource source, float amount, Operation<Boolean> original) {
        return FireResearchAccess.nativeHurt((LivingEntity) (Object) this, source, () -> original.call(source, amount));
    }

    @WrapOperation(method = "actuallyHurt(Lnet/minecraft/world/damagesource/DamageSource;F)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V"), require = 1, expect = 1, allow = 1)
    private void huntersgates$actualResearchHp(LivingEntity target, float health, Operation<Void> original,
                                              DamageSource source, float amount) {
        float before = target.getHealth(); original.call(target, health);
        FireResearchAccess.nativeDamage(target, source, before, target.getHealth());
    }
}
