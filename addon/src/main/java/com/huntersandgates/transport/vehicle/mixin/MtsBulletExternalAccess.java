package com.huntersandgates.transport.vehicle.mixin;

import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets="minecrafttransportsimulator.packets.instances.PacketEntityBulletHitExternalEntity",remap=false)
public interface MtsBulletExternalAccess {
    @Accessor("entityID") UUID hg$victim();
}
