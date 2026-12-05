package com.huntersandgates.progression.epic.mixin;

import com.huntersandgates.progression.epic.NativeEpicPhysicalRuntime;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import yesman.epicfight.api.event.types.entity.ModifyBaseDamageEvent;
import yesman.epicfight.api.utils.math.ValueModifier;

@Mixin(value = ModifyBaseDamageEvent.class, remap = false)
public abstract class EpicPhysicalModifyBaseEventMixin {
    @WrapMethod(method = "calculateModifiedDamage()F", require = 1, expect = 1, allow = 1)
    private float hg$exactEvaluationScope(Operation<Float> original) {
        return NativeEpicPhysicalRuntime.evaluation((ModifyBaseDamageEvent) (Object) this, () -> original.call());
    }

    @WrapOperation(method = "calculateModifiedDamage()F",
            at = @At(value = "INVOKE", target = "Lyesman/epicfight/api/utils/math/ValueModifier$ResultCalculator;getResult(F)F"),
            require = 1, expect = 1, allow = 1)
    private float hg$originalBaseCalculator(ValueModifier.ResultCalculator calculator, float amount, Operation<Float> original) {
        return NativeEpicPhysicalRuntime.baseCalculator(calculator, amount, () -> original.call(calculator, amount));
    }
}
