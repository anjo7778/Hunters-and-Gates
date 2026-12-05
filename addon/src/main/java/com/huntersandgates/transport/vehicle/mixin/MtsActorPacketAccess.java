package com.huntersandgates.transport.vehicle.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Exact MTS 24.0.0 field access, enabled only by the version-gated mixin plugin. */
@Mixin(targets={"minecrafttransportsimulator.packets.components.APacketEntityInteract"}, remap=false)
public interface MtsActorPacketAccess {
    @Accessor("entityID") java.util.UUID hg$actor();
}
