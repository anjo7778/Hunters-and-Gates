package com.huntersandgates.mixin;

import com.huntersandgates.progression.NativePlayerPhysicalRuntime;
import com.huntersandgates.progression.NativePhysicalObservations;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Bind the actual hit before its original incoming listeners may cause another hit. */
@Mixin(LivingEntity.class)
public abstract class NativePlayerPhysicalDamageMixin {
    @WrapOperation(method = "hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z",
            at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/common/CommonHooks;onEntityIncomingDamage(Lnet/minecraft/world/entity/LivingEntity;Lnet/neoforged/neoforge/common/damagesource/DamageContainer;)Z", remap = false),
            require = 1, expect = 1, allow = 1)
    private boolean hg$bindNativePhysicalContainer(LivingEntity target, DamageContainer container,
                                                   Operation<Boolean> original) {
        NativePlayerPhysicalRuntime.incomingNativeContainer(target, container);
        NativePhysicalObservations.incoming(target, container);
        return original.call(target, container);
    }
}
