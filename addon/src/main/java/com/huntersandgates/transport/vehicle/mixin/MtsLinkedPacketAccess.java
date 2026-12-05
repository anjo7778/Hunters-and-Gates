package com.huntersandgates.transport.vehicle.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Exact MTS 24.0.0 field access, enabled only by the version-gated mixin plugin. */
@Mixin(targets={"minecrafttransportsimulator.packets.instances.PacketPartInteractable", "minecrafttransportsimulator.packets.instances.PacketPartEngine", "minecrafttransportsimulator.packets.instances.PacketTileEntityFuelPumpConnection", "minecrafttransportsimulator.packets.instances.PacketTileEntityLoaderConnection"}, remap=false)
public interface MtsLinkedPacketAccess {
    @Accessor("linkedID") java.util.UUID hg$linked();
}
