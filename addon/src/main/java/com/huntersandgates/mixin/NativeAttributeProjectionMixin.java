package com.huntersandgates.mixin;

import com.huntersandgates.progression.NativeAttributeProjection;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Observe after all original modifiers and before/after the real native range check. */
@Mixin(AttributeInstance.class)
public abstract class NativeAttributeProjectionMixin implements NativeAttributeProjection {
    @Shadow @Final private Holder<Attribute> attribute;
    @Unique private Sample hg$physicalProjection;

    @WrapOperation(method = "calculateValue()D",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/ai/attributes/Attribute;sanitizeValue(D)D"),
            require = 1, expect = 1, allow = 1)
    private double hg$observeOriginalAttributeRange(Attribute owner, double candidate, Operation<Double> original) {
        double value = original.call(owner, candidate);
        if (attribute.equals(Attributes.MAX_HEALTH) || attribute.equals(Attributes.ATTACK_DAMAGE))
            hg$physicalProjection = new Sample(candidate, value);
        return value;
    }

    @Override public Sample hg$physicalProjection() { return hg$physicalProjection; }
}
