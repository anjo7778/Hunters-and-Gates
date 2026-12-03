package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeRoadHookTestControl;
import com.huntersandgates.worldgen.WorldCityServer;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Map;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Preserve the original plan and factor computations after their input read. */
@Mixin(value = WorldCityServer.class, remap = false)
public abstract class NativeRoadHookCityTestMixin {
    @WrapOperation(method = "planFor",
            at = @At(value = "INVOKE", target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"),
            require = 1, allow = 1)
    private static Object huntersgates$scopedPlan(Map<?, ?> values, Object level, Operation<Object> original) {
        return NativeRoadHookTestControl.lookup(NativeRoadHookTestControl.Owner.CITY, level, original.call(values, level));
    }

    @WrapOperation(method = "cityFactor",
            at = @At(value = "INVOKE", target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"),
            require = 1, allow = 1)
    private static Object huntersgates$scopedFactorInputs(Map<?, ?> values, Object level, Operation<Object> original) {
        return NativeRoadHookTestControl.lookup(NativeRoadHookTestControl.Owner.CITY, level, original.call(values, level));
    }
}
