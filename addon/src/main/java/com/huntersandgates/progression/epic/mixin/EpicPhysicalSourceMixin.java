package com.huntersandgates.progression.epic.mixin;

import com.huntersandgates.progression.epic.NativeEpicPhysicalAccess;
import com.huntersandgates.progression.epic.NativeEpicPhysicalRuntime;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Set;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import yesman.epicfight.api.utils.math.ValueModifier;
import yesman.epicfight.world.damagesource.EpicFightDamageSource;
import yesman.epicfight.world.damagesource.ExtraDamageInstance;

@Mixin(value = EpicFightDamageSource.class, remap = false)
public abstract class EpicPhysicalSourceMixin implements NativeEpicPhysicalAccess.Source {
    @Shadow @Final private Set<ExtraDamageInstance> extraDamages;
    @Override public Set<ExtraDamageInstance> hg$epicPhysicalExtras() { return extraDamages; }

    @WrapMethod(method = "calculateDamageAgainst(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/LivingEntity;F)F",
            require = 1, expect = 1, allow = 1)
    private float hg$sourceScope(Entity actor, LivingEntity target, float amount, Operation<Float> original) {
        return NativeEpicPhysicalRuntime.source((EpicFightDamageSource) (Object) this, actor, target, amount,
                () -> original.call(actor, target, amount));
    }

    @WrapOperation(method = "calculateDamageAgainst(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/LivingEntity;F)F",
            at = @At(value = "INVOKE", target = "Lyesman/epicfight/api/utils/math/ValueModifier$ResultCalculator;getResult(F)F"),
            require = 1, expect = 1, allow = 1)
    private float hg$actualSourceCalculator(ValueModifier.ResultCalculator calculator, float amount, Operation<Float> original) {
        return NativeEpicPhysicalRuntime.sourceCalculator(calculator, amount, () -> original.call(calculator, amount));
    }

    @WrapOperation(method = "lambda$calculateDamageAgainst$0(Lorg/apache/commons/lang3/mutable/MutableFloat;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;FLyesman/epicfight/world/damagesource/ExtraDamageInstance;)V",
            at = @At(value = "INVOKE", target = "Lyesman/epicfight/world/damagesource/ExtraDamageInstance;get(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;F)F"),
            require = 1, expect = 1, allow = 1)
    private float hg$actualExtraCall(ExtraDamageInstance extra, LivingEntity actor, ItemStack item,
            LivingEntity target, float amount, Operation<Float> original) {
        return NativeEpicPhysicalRuntime.extraCall((EpicFightDamageSource) (Object) this,
                extra, actor, item, target, amount, () -> original.call(extra, actor, item, target, amount));
    }
}
