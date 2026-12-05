package com.huntersandgates.transport.vehicle.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Exact MTS 24.0.0 field access, enabled only by the version-gated mixin plugin. */
@Mixin(targets={"mcinterface1211.InterfacePacket$WrapperPayload"}, remap=false)
public interface MtsPayloadAccess {
    @Accessor("packet") minecrafttransportsimulator.packets.components.APacketBase hg$packet();
}
