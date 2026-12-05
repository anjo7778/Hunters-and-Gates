package com.huntersandgates.mixin;

import com.huntersandgates.progression.NativePlayerPhysicalRuntime;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.Holder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The pinned original attack formula stays intact; observe its actual native terms and hit calls. */
@Mixin(Player.class)
public abstract class NativePlayerPhysicalAttackMixin {
    @WrapMethod(method = "attack(Lnet/minecraft/world/entity/Entity;)V", require = 1, expect = 1, allow = 1)
    private void hg$physicalAttackScope(Entity target, Operation<Void> original) {
        NativePlayerPhysicalRuntime.originalAttack((Player) (Object) this, target, () -> original.call(target));
    }

    @WrapOperation(method = "attack(Lnet/minecraft/world/entity/Entity;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getAttributeValue(Lnet/minecraft/core/Holder;)D", ordinal = 0),
            require = 1, expect = 1, allow = 1)
    private double hg$physicalAttackAttribute(Player player, Holder<Attribute> type, Operation<Double> original) {
        double value = original.call(player, type);
        NativePlayerPhysicalRuntime.attackAttribute(player, type, value);
        return value;
    }

    @WrapOperation(method = "attack(Lnet/minecraft/world/entity/Entity;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getAttackStrengthScale(F)F"),
            require = 1, expect = 1, allow = 1)
    private float hg$physicalAttackStrength(Player player, float partialTick, Operation<Float> original) {
        float value = original.call(player, partialTick);
        NativePlayerPhysicalRuntime.attackStrength(player, value);
        return value;
    }

    @WrapOperation(method = "attack(Lnet/minecraft/world/entity/Entity;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/Item;getAttackDamageBonus(Lnet/minecraft/world/entity/Entity;FLnet/minecraft/world/damagesource/DamageSource;)F"),
            require = 1, expect = 1, allow = 1)
    private float hg$physicalBeforeItemBonus(Item item, Entity target, float cooledAttribute,
                                             DamageSource source, Operation<Float> original) {
        NativePlayerPhysicalRuntime.beforeItemBonus((Player) (Object) this, target, source, cooledAttribute);
        return original.call(item, target, cooledAttribute, source);
    }

    @WrapOperation(method = "attack(Lnet/minecraft/world/entity/Entity;)V",
            at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/event/entity/player/CriticalHitEvent;getDamageMultiplier()F", remap = false),
            require = 1, expect = 1, allow = 1)
    private float hg$physicalCriticalMultiplier(CriticalHitEvent event, Operation<Float> original) {
        float value = original.call(event);
        NativePlayerPhysicalRuntime.criticalMultiplier((Player) (Object) this, value);
        return value;
    }

    @WrapOperation(method = "attack(Lnet/minecraft/world/entity/Entity;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),
            require = 1, expect = 1, allow = 1)
    private boolean hg$physicalPrimaryHit(Entity target, DamageSource source, float amount, Operation<Boolean> original) {
        return NativePlayerPhysicalRuntime.originalPrimaryHit((Player) (Object) this, target, source, amount,
                () -> original.call(target, source, amount));
    }

    @WrapOperation(method = "attack(Lnet/minecraft/world/entity/Entity;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getAttributeValue(Lnet/minecraft/core/Holder;)D", ordinal = 1),
            require = 1, expect = 1, allow = 1)
    private double hg$physicalSweepingRatio(Player player, Holder<Attribute> type, Operation<Double> original) {
        double value = original.call(player, type);
        NativePlayerPhysicalRuntime.sweepingRatio(player, type, value);
        return value;
    }

    @WrapOperation(method = "attack(Lnet/minecraft/world/entity/Entity;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),
            require = 1, expect = 1, allow = 1)
    private boolean hg$physicalSweepHit(LivingEntity target, DamageSource source, float amount, Operation<Boolean> original) {
        return NativePlayerPhysicalRuntime.originalSweepHit((Player) (Object) this, target, source, amount,
                () -> original.call(target, source, amount));
    }
}
