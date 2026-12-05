package com.huntersandgates.transport.vehicle.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Exact MTS 24.0.0 field access, enabled only by the version-gated mixin plugin. */
@Mixin(targets={"minecrafttransportsimulator.packets.components.APacketEntity", "minecrafttransportsimulator.packets.instances.PacketItemInteractable"}, remap=false)
public interface MtsEntityPacketAccess {
    @Accessor("uniqueUUID") java.util.UUID hg$target();
}
