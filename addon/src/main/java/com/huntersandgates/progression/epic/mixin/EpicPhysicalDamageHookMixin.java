package com.huntersandgates.progression.epic.mixin;

import com.huntersandgates.progression.epic.NativeEpicPhysicalRuntime;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.function.Consumer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import yesman.epicfight.api.event.impl.VanillaEntityEventHooks;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.world.damagesource.EpicFightDamageSource;

@Mixin(value = VanillaEntityEventHooks.class, remap = false)
public abstract class EpicPhysicalDamageHookMixin {
    @WrapMethod(method = "onCalculateDamagePre(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FLjava/util/function/Consumer;)V",
            require = 1, expect = 1, allow = 1)
    private static void hg$preScope(LivingEntity target, DamageSource source, float amount,
            Consumer<Float> consumer, Operation<Void> original) {
        NativeEpicPhysicalRuntime.pre(target, source, amount, consumer,
                () -> original.call(target, source, amount, consumer));
    }

    @WrapOperation(method = "onCalculateDamagePre(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FLjava/util/function/Consumer;)V",
            at = @At(value = "INVOKE", target = "Lyesman/epicfight/world/capabilities/entitypatch/LivingEntityPatch;getModifiedBaseDamage(F)F"),
            require = 1, expect = 1, allow = 1)
    private static float hg$baseCalculationCall(LivingEntityPatch<?> patch, float amount, Operation<Float> original) {
        return NativeEpicPhysicalRuntime.baseCall(patch, amount, () -> original.call(patch, amount));
    }

    @WrapOperation(method = "onCalculateDamagePre(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FLjava/util/function/Consumer;)V",
            at = @At(value = "INVOKE", target = "Lyesman/epicfight/world/damagesource/EpicFightDamageSource;calculateDamageAgainst(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/LivingEntity;F)F"),
            require = 1, expect = 1, allow = 1)
    private static float hg$sourceCalculationCall(EpicFightDamageSource source, Entity actor,
            LivingEntity target, float amount, Operation<Float> original) {
        return NativeEpicPhysicalRuntime.sourceCall(source, actor, target, amount,
                () -> original.call(source, actor, target, amount));
    }
}
