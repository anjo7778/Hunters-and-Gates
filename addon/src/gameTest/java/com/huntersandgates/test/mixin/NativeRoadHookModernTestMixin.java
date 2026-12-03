package com.huntersandgates.test.mixin;

import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.test.NativeRoadHookTestControl;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Map;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Only the development GameTest mod changes these query inputs. */
@Mixin(value = ModernWorldServer.class, remap = false)
public abstract class NativeRoadHookModernTestMixin {
    @WrapOperation(method = "enabled",
            at = @At(value = "INVOKE", target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"),
            require = 1, allow = 1)
    private static Object huntersgates$scopedActivation(Map<?, ?> values, Object level, Operation<Object> original) {
        return NativeRoadHookTestControl.lookup(NativeRoadHookTestControl.Owner.MODERN, level, original.call(values, level));
    }
}
