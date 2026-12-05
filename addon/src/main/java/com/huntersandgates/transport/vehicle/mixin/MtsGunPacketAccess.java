package com.huntersandgates.transport.vehicle.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Exact MTS 24.0.0 field access, enabled only by the version-gated mixin plugin. */
@Mixin(targets={"minecrafttransportsimulator.packets.instances.PacketEntityBulletHitBlock", "minecrafttransportsimulator.packets.instances.PacketEntityBulletHitEntity", "minecrafttransportsimulator.packets.instances.PacketEntityBulletHitExternalEntity", "minecrafttransportsimulator.packets.instances.PacketEntityBulletHitGeneric"}, remap=false)
public interface MtsGunPacketAccess {
    @Accessor("gunID") java.util.UUID hg$gun();
}
