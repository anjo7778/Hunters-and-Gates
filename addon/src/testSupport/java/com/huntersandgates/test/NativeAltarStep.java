package com.huntersandgates.test;

import java.util.function.Predicate;
import net.minecraft.world.phys.Vec3;

/** The original bounded player step shared by planning and actual altar input. */
final class NativeAltarStep {
    static Vec3 next(Vec3 from,Vec3 destination) {
        var delta=destination.subtract(from);double distance=delta.length();
        return distance<.001?from:from.add(delta.scale(Math.min(4,distance)/distance));
    }
    static boolean clearEndpoints(Vec3 from,Vec3 destination,Predicate<Vec3> bodyClear) {
        return bodyClear.test(destination)&&bodyClear.test(next(from,destination));
    }
    private NativeAltarStep() {}
}
