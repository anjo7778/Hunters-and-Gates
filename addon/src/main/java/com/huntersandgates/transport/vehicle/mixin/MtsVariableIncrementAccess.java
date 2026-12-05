package com.huntersandgates.transport.vehicle.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Exact MTS 24.0.0 field access, enabled only by the version-gated mixin plugin. */
@Mixin(targets={"minecrafttransportsimulator.packets.instances.PacketEntityVariableIncrement"}, remap=false)
public interface MtsVariableIncrementAccess {
    @Accessor("incrementValue") double hg$increment();
    @Accessor("minValue") double hg$minimum();
    @Accessor("maxValue") double hg$maximum();
}
