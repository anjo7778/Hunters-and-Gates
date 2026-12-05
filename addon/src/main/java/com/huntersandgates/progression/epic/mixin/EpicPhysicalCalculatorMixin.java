package com.huntersandgates.progression.epic.mixin;

import com.huntersandgates.progression.NativeEpicPhysicalMath;
import com.huntersandgates.progression.epic.NativeEpicPhysicalAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import yesman.epicfight.api.utils.math.ValueModifier;

@Mixin(value = ValueModifier.ResultCalculator.class, remap = false)
public abstract class EpicPhysicalCalculatorMixin implements NativeEpicPhysicalAccess.Calculator {
    @Shadow private float set;
    @Shadow private float add;
    @Shadow private float multiply;
    @Override public NativeEpicPhysicalMath.Calculator hg$epicPhysicalFields() {
        return new NativeEpicPhysicalMath.Calculator(set, add, multiply);
    }
}
