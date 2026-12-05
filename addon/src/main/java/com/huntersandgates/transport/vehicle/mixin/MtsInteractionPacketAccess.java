package com.huntersandgates.transport.vehicle.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Exact MTS 24.0.0 interaction intent, read before native tool or attack handling. */
@Mixin(targets="minecrafttransportsimulator.packets.instances.PacketEntityInteract", remap=false)
public interface MtsInteractionPacketAccess {
    @Accessor("hitBoxLocalCenter") minecrafttransportsimulator.baseclasses.Point3D hg$hitBoxLocalCenter();
    @Accessor("leftClick") boolean hg$leftClick();
    @Accessor("rightClick") boolean hg$rightClick();
}
