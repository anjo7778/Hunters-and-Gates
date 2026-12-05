package com.huntersandgates.test.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Reads only the immutable JSON already serialized by the original native packet constructor. */
@Mixin(targets="org.mtr.packet.PacketRequestResponseBase",remap=false)
public interface RailPacketContentAccess {
    @Accessor("content") String huntersgates$originalPacketContent();
}
