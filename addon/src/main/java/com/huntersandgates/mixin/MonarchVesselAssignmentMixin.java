package com.huntersandgates.mixin;

import com.huntersandgates.monarch.MonarchVessels;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.Entity;
import net.solocraft.api.vessel.Vessel;
import net.solocraft.api.vessel.VesselRegistry;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = VesselRegistry.class, remap = false)
abstract class MonarchVesselAssignmentMixin {
    @WrapMethod(method = "assign(Lnet/minecraft/world/entity/Entity;Lnet/solocraft/api/vessel/Vessel;)Z")
    private static boolean huntersgates$earnedMonarch(Entity actor, Vessel vessel, Operation<Boolean> original) {
        return MonarchVessels.assign(actor, vessel, () -> original.call(actor, vessel));
    }
}
