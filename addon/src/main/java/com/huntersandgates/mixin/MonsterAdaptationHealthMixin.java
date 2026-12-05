package com.huntersandgates.mixin;

import com.huntersandgates.monster.MonsterEvolutionRuntime;
import com.huntersandgates.monster.MonsterGuardEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Observes only the conserved guard's actual native health loss; cancellation and defenses run unchanged. */
@Mixin(LivingEntity.class)
public abstract class MonsterAdaptationHealthMixin {
    @WrapOperation(method = "actuallyHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V"))
    private void huntersgates$observedProjectileWound(LivingEntity entity, float health, Operation<Void> original,
                                                    DamageSource source, float amount) {
        float before = entity.getHealth();
        original.call(entity, health);
        if (entity instanceof MonsterGuardEntity guard)
            MonsterEvolutionRuntime.nativeWound(guard, source, before, guard.getHealth());
    }
}
