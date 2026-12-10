package com.huntersandgates.transport.service.mixin;

import com.huntersandgates.transport.service.NativeFallbackRailGeometry;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import org.mtr.core.data.ClientData;
import org.mtr.core.data.Data;
import org.mtr.core.data.PathData;
import org.mtr.core.data.Rail;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = PathData.class, remap = false)
public abstract class MtrPathDataFallbackGeometryMixin {
    @Unique private NativeFallbackRailGeometry huntersgates$fallbackGeometry;

    /** Native writePathCache still performs every real-rail lookup. Its missing
     * rail branch does not advance the native cooldown and may run each frame. */
    @WrapOperation(method = "writePathCache(Lorg/mtr/core/data/Data;)V",
            at = @At(value = "INVOKE", target = "Lorg/mtr/core/data/PathData;defaultRail()Lorg/mtr/core/data/Rail;"),
            require = 1, allow = 1)
    private Rail huntersgates$reuseOnlyClientFallbackMath(PathData self, Operation<Rail> original,
                                                        @Local(argsOnly = true) Data data) {
        if (!(data instanceof ClientData)) return original.call(self);
        if (huntersgates$fallbackGeometry == null) huntersgates$fallbackGeometry = new NativeFallbackRailGeometry();
        return huntersgates$fallbackGeometry.construct(() -> original.call(self));
    }
}
