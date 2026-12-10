package com.huntersandgates.transport.service.mixin;

import com.huntersandgates.transport.service.NativeFallbackRailGeometry;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.mtr.core.data.Position;
import org.mtr.core.data.Rail;
import org.mtr.core.data.RailMath;
import org.mtr.core.tool.Angle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = Rail.class, remap = false)
public abstract class MtrRailFallbackGeometryMixin {
    @WrapOperation(method = "<init>(Lorg/mtr/core/data/Position;Lorg/mtr/core/tool/Angle;"
            + "Lorg/mtr/core/data/Position;Lorg/mtr/core/tool/Angle;Lorg/mtr/core/data/Rail$Shape;DJDDDDDDDDDDD"
            + "Lorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;JJZZZZZZLorg/mtr/core/data/TransportMode;)V",
            // The pinned constructor has one NEW in each endpoint-order branch.
            at = @At(value = "NEW", target = "org/mtr/core/data/RailMath"), require = 2, allow = 2)
    private RailMath huntersgates$reuseImmutableFallbackMath(Position first, Angle firstAngle,
            Position second, Angle secondAngle, Rail.Shape shape, double verticalRadius, int tiltPoints,
            double tiltAngle1, double tiltDistance1a, double tiltAngle1a, double tiltAngle1b,
            double tiltDistance1b, double tiltMiddle, double tiltDistance2b, double tiltAngle2b,
            double tiltAngle2a, double tiltDistance2a, double tiltAngle2, Operation<RailMath> original) {
        if (!NativeFallbackRailGeometry.active()) return original.call(first, firstAngle, second, secondAngle,
                shape, verticalRadius, tiltPoints, tiltAngle1, tiltDistance1a, tiltAngle1a, tiltAngle1b,
                tiltDistance1b, tiltMiddle, tiltDistance2b, tiltAngle2b, tiltAngle2a, tiltDistance2a, tiltAngle2);
        NativeFallbackRailGeometry.Key key = first == null || second == null || firstAngle == null
                || secondAngle == null || shape == null ? null : new NativeFallbackRailGeometry.Key(
                first.getX(), first.getY(), first.getZ(), firstAngle.ordinal(),
                second.getX(), second.getY(), second.getZ(), secondAngle.ordinal(), shape.ordinal(),
                verticalRadius, tiltPoints, tiltAngle1, tiltDistance1a, tiltAngle1a, tiltAngle1b,
                tiltDistance1b, tiltMiddle, tiltDistance2b, tiltAngle2b, tiltAngle2a, tiltDistance2a, tiltAngle2);
        return (RailMath) NativeFallbackRailGeometry.geometry(key, () -> original.call(first, firstAngle,
                second, secondAngle, shape, verticalRadius, tiltPoints, tiltAngle1, tiltDistance1a,
                tiltAngle1a, tiltAngle1b, tiltDistance1b, tiltMiddle, tiltDistance2b, tiltAngle2b,
                tiltAngle2a, tiltDistance2a, tiltAngle2));
    }
}
