package com.huntersandgates.progression.epic.mixin;

import com.huntersandgates.progression.epic.NativeEpicPhysicalAccess;
import com.huntersandgates.progression.epic.NativeEpicPhysicalRuntime;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import yesman.epicfight.world.damagesource.ExtraDamageInstance;

@Mixin(value = ExtraDamageInstance.class, remap = false)
public abstract class EpicPhysicalExtraMixin implements NativeEpicPhysicalAccess.Extra {
    @Shadow @Final private ExtraDamageInstance.ExtraDamage calculator;
    @Override public ExtraDamageInstance.ExtraDamage hg$epicPhysicalDefinition() { return calculator; }

    @WrapMethod(method = "get(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;F)F",
            require = 1, expect = 1, allow = 1)
    private float hg$extraScope(LivingEntity actor, ItemStack item, LivingEntity target, float amount, Operation<Float> original) {
        return NativeEpicPhysicalRuntime.extra((ExtraDamageInstance) (Object) this, actor, item, target, amount,
                () -> original.call(actor, item, target, amount));
    }

    @WrapOperation(method = "get(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;F)F",
            at = @At(value = "INVOKE", target = "Lyesman/epicfight/world/damagesource/ExtraDamageInstance$ExtraDamageFunction;getBonusDamage(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;F[F)F"),
            require = 1, expect = 1, allow = 1)
    private float hg$actualExtraFunction(ExtraDamageInstance.ExtraDamageFunction function, LivingEntity actor,
            ItemStack item, LivingEntity target, float amount, float[] params, Operation<Float> original) {
        return NativeEpicPhysicalRuntime.extraFunction(function, actor, item, target, amount, params,
                () -> original.call(function, actor, item, target, amount, params));
    }

    @WrapMethod(method = "lambda$static$2(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;F[F)F",
            require = 1, expect = 1, allow = 1)
    private static float hg$actualSweepingExtra(LivingEntity actor, ItemStack item, LivingEntity target,
            float amount, float[] params, Operation<Float> original) {
        return NativeEpicPhysicalRuntime.knownExtra(true, actor, item, target, amount, params,
                () -> original.call(actor, item, target, amount, params));
    }

    @WrapMethod(method = "lambda$static$0(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;F[F)F",
            require = 1, expect = 1, allow = 1)
    private static float hg$actualMissingHealthExtra(LivingEntity actor, ItemStack item, LivingEntity target,
            float amount, float[] params, Operation<Float> original) {
        return NativeEpicPhysicalRuntime.knownExtra(false, actor, item, target, amount, params,
                () -> original.call(actor, item, target, amount, params));
    }

    @WrapOperation(method = "lambda$static$2(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;F[F)F",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getEnchantmentLevel(Lnet/minecraft/core/Holder;)I"),
            require = 1, expect = 1, allow = 1)
    private static int hg$observedEnchantmentLevel(ItemStack item, Holder<Enchantment> enchantment, Operation<Integer> original) {
        int level = original.call(item, enchantment);
        NativeEpicPhysicalRuntime.sweepingLevel(item, enchantment, level);
        return level;
    }
}
