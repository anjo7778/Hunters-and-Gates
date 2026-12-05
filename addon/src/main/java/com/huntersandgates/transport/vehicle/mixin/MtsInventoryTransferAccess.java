package com.huntersandgates.transport.vehicle.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Exact MTS 24.0.0 field access, enabled only by the version-gated mixin plugin. */
@Mixin(targets={"minecrafttransportsimulator.packets.instances.PacketPlayerItemTransfer"}, remap=false)
public interface MtsInventoryTransferAccess {
    @Accessor("inventorySlot") int hg$inventorySlot();
    @Accessor("playerSlot") int hg$playerSlot();
    @Accessor("saveToPlayer") boolean hg$saveToPlayer();
}
