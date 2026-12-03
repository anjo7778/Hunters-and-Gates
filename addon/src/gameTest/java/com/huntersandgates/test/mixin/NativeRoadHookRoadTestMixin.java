package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeRoadHookTestControl;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Map;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Preserve the original plan and city-grade computations after their input read. */
@Mixin(value = RoadConstructionServer.class, remap = false)
public abstract class NativeRoadHookRoadTestMixin {
    @WrapOperation(method = "planFor",
            at = @At(value = "INVOKE", target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"),
            require = 1, allow = 1)
    private static Object huntersgates$scopedPlan(Map<?, ?> values, Object level, Operation<Object> original) {
        return NativeRoadHookTestControl.lookup(NativeRoadHookTestControl.Owner.ROAD, level, original.call(values, level));
    }

    @WrapOperation(method = "cityLevelFor",
            at = @At(value = "INVOKE", target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"),
            require = 1, allow = 1)
    private static Object huntersgates$scopedGradeInputs(Map<?, ?> values, Object level, Operation<Object> original) {
        return NativeRoadHookTestControl.lookup(NativeRoadHookTestControl.Owner.ROAD, level, original.call(values, level));
    }
}
