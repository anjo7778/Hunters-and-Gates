package com.huntersandgates.transport.vehicle.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Exact MTS 24.0.0 field access, enabled only by the version-gated mixin plugin. */
@Mixin(targets={"minecrafttransportsimulator.packets.instances.PacketEntityTowingChange"}, remap=false)
public interface MtsTowingPacketAccess {
    @Accessor("connectionData") minecrafttransportsimulator.mcinterface.IWrapperNBT hg$connection();
}
